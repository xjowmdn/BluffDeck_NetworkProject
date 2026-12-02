package server;

import java.util.Vector;

import common.Protocol;

// 한 방의 게임 진행 (턴·라운드, 타이머, 러시안룰렛·탈락, 연결 끊김) (F06, F07, F08, F12)
// 카드 분배·내기 검사·판정은 CardTable이 하고, 이 클래스는 그 결과를 보고 다음 진행을 정해서 전송한다.
// 모든 메서드는 Room의 synchronized 메서드 안에서만 불린다. 그래서 이 클래스에는 synchronized를 붙이지 않는다.
// Room 잠금 안에서 실행되므로 Thread.sleep을 쓰면 안 된다 (기다리는 일은 RoundWait, RouletteWait 스레드가 잠금 밖에서 한다).
public class GameEngine {

	public static final int ROUND_WAIT_SECONDS = 3; // 라운드가 끝나고 다음 라운드까지 기다리는 시간 (rules.md 2.6)
	public static final int ROULETTE_WAIT_SECONDS = 3; // 룰렛을 당긴 뒤 화면 연출을 위해 기다리는 시간 (rules.md 3장)

	// 게임 진행 상태
	private static final int STATE_READY = 0; // start() 전
	private static final int STATE_TURN = 1; // 누군가의 턴을 기다리는 중
	private static final int STATE_ROUND_WAIT = 2; // ROUND_END를 보내고 다음 라운드를 기다리는 중
	private static final int STATE_OVER = 3; // 게임 끝
	private static final int STATE_ROULETTE_WAIT = 4; // ROULETTE를 보내고 연출이 끝나기를 기다리는 중

	// 룰렛 대기가 끝난 뒤 할 일
	private static final int AFTER_START_IDX = 0; // 룰렛을 당긴 사람(탈락했으면 다음 사람)의 턴 = startTurn(startIdx)
	private static final int AFTER_END_ROUND = 1; // 라운드 종료 = endRound()
	private static final int AFTER_SAME_TURN = 2; // 고발한 사람의 턴을 다시 시작 = startTurn(turnIdx)

	// 플레이어 한 명 (살아 있는 사람만 players에 들어 있다)
	class Player {
		UserService user; // 본인에게만 보낼 때(손패) 쓴다
		String name;
		Roulette roulette = new Roulette(); // 게임 시작 때 한 번 만들고 라운드가 바뀌어도 그대로 쓴다 (rules.md 3장)
		Item item; // 이번 라운드에 받은 아이템. 라운드마다 새로 받는다 (rules.md 5장)

		Player(UserService user) {
			this.user = user;
			this.name = user.getUserName();
		}
	}

	private Room room;
	private CardTable table = new CardTable();
	private Vector<Player> players = new Vector<Player>(); // 살아 있는 사람, 턴 순서 = 입장 순서 (역회전이면 거꾸로)
	private int state = STATE_READY;
	private int roundNo = 0;
	private int turnNo = 0; // 매 턴 1씩 증가. 요청의 턴 번호와 비교한다
	private int turnIdx = 0; // 지금 턴인 사람의 players 안 위치
	private int startIdx = 0; // 판정 뒤 턴, 다음 라운드 첫 턴을 잡을 사람의 위치
	private int direction = 1; // 턴 방향. 1이면 입장 순서, -1이면 반대 (역회전을 쓸 때마다 부호가 바뀜)
	private boolean forceCheck = false; // 지금 턴이 강제 검사인지 (rules.md 2.5)
	private boolean pulledThisRound = false; // 이번 라운드에 누군가 룰렛을 당겼는지
	private TurnTimer timer = null;
	private int afterWait = AFTER_START_IDX; // 룰렛 대기가 끝나면 할 일
	private String pendingOut = null; // 룰렛으로 탈락했지만 아직 PLAYER_OUT을 보내지 않은 사람. 없으면 null
	private Traitor traitor = null; // 배신자 모드가 아니거나 3명 미만이면 null (임동욱 추가)

	public GameEngine(Room room) {
		this.room = room;
	}

	// 게임 시작: 방 사람 전원을 입장 순서대로 플레이어로 만들고 1라운드를 시작한다
	public void start() {
		Vector<UserService> users = room.getUsers();
		for (int i = 0; i < users.size(); i++) {
			players.add(new Player(users.get(i)));
		}
		// 배신자 모드: 역할을 전원에게 각자 보낸다 (rules.md 6장, 임동욱 추가)
		if (room.isTraitorMode() && players.size() >= Traitor.MIN_PLAYERS) {
			traitor = new Traitor(aliveNames());
			for (int i = 0; i < players.size(); i++) {
				Player p = players.get(i);
				p.user.WriteOne(traitor.roleMessage(p.name));
			}
		}
		startIdx = 0; // 1라운드는 입장 순서 첫 번째 사람부터 (rules.md 2.1)
		startRound();
	}

	public boolean isOver() {
		return state == STATE_OVER;
	}

	// ---------- Room에서 부르는 메서드 ----------

	// PLAY, DOUBT, USE_ITEM, ACCUSE 처리. args[1]은 턴 번호
	public void handle(UserService user, String[] args) {
		if (args.length < 2)
			return;
		int no;
		try {
			no = Integer.parseInt(args[1]);
		} catch (NumberFormatException e) {
			return;
		}
		// 턴 번호가 다르면 시간 초과 뒤 늦게 온 요청이므로 응답 없이 무시 (rules.md 2.7)
		if (state != STATE_TURN || no != turnNo)
			return;

		Player p = players.get(turnIdx);
		if (p.user != user) {
			user.WriteOne(Protocol.ERROR + Protocol.SEP + "지금은 내 차례가 아닙니다");
			return;
		}

		switch (args[0]) {
		case Protocol.PLAY:
			String cards = "";
			if (args.length >= 3)
				cards = args[2];
			String reason = table.play(p.name, cards);
			if (reason != null) {
				user.WriteOne(Protocol.ERROR + Protocol.SEP + reason);
				return;
			}
			afterPlay(p);
			break;
		case Protocol.DOUBT:
			doubt(p);
			break;
		case Protocol.USE_ITEM:
			String kind = "";
			if (args.length >= 3)
				kind = args[2];
			useItem(p, kind);
			break;
		case Protocol.ACCUSE: // 임동욱 추가
			String target = "";
			if (args.length >= 3)
				target = args[2];
			accuse(p, target);
			break;
		}
	}

	// TurnTimer가 1초마다 부른다. 지금 턴의 타이머일 때만 남은 시간을 보낸다
	public void onTimer(int no, int remain) {
		if (state != STATE_TURN || no != turnNo)
			return;
		room.WriteAll(Protocol.TIMER + Protocol.SEP + remain);
	}

	// TurnTimer가 0초가 되면 부른다. 손패 첫 번째 카드 1장을 대신 낸다 (rules.md 2.7)
	public void onTimeout(int no) {
		if (state != STATE_TURN || no != turnNo)
			return;
		Player p = players.get(turnIdx);
		room.WriteAll(Protocol.TIMEOUT + Protocol.SEP + p.name);
		table.autoPlay(p.name);
		afterPlay(p);
	}

	// ROUND_END 후 3초 대기가 끝나면 부른다
	public void nextRound() {
		if (state != STATE_ROUND_WAIT) // 대기 중이 아니면(이미 끝난 게임의 늦은 호출 등) 무시
			return;
		startRound();
	}

	// ROULETTE 후 3초 대기가 끝나면 부른다. 미뤄 둔 탈락 알림을 보내고, 게임이 안 끝났으면 저장해 둔 할 일을 한다
	public void afterRoulette() {
		if (state != STATE_ROULETTE_WAIT) // 대기 중이 아니면(기다리는 동안 게임이 끝난 경우 등) 무시
			return;
		sendPendingOut();
		if (checkGameOver())
			return;
		switch (afterWait) {
		case AFTER_START_IDX:
			startTurn(startIdx);
			break;
		case AFTER_END_ROUND:
			endRound();
			break;
		case AFTER_SAME_TURN:
			startTurn(turnIdx);
			break;
		}
	}

	// 게임 중에 나가거나 연결이 끊긴 사람 (Room의 목록에서는 이미 빠진 뒤에 불린다)
	public void playerLeft(UserService user) {
		if (state == STATE_OVER)
			return;
		Player p = findPlayer(user);
		if (p == null) // 이미 탈락해서 관전 중이던 사람이면 게임에는 영향이 없다
			return;
		// 룰렛 대기 중에 나갔으면 먼저 탈락한 사람의 알림을 보내서 PLAYER_OUT 순서를 맞춘다
		sendPendingOut();
		boolean wasTurn = (state == STATE_TURN && players.indexOf(p) == turnIdx);
		room.WriteAll(Protocol.PLAYER_OUT + Protocol.SEP + p.name + Protocol.SEP + Protocol.OUT_DISCONNECT);
		removePlayer(p);
		if (checkGameOver())
			return;
		if (wasTurn) { // 턴인 사람이 나갔으면 그 자리의 다음 사람에게 턴을 넘긴다
			stopTimer();
			startTurn(turnIdx);
		}
	}

	// ---------- 진행 ----------

	// 라운드 시작: 카드를 나눠 주고 첫 턴을 시작한다 (rules.md 2.1)
	private void startRound() {
		roundNo++;
		pulledThisRound = false;
		table.startRound(aliveNames());
		room.WriteAll(table.roundStartMessage(roundNo));
		for (int i = 0; i < players.size(); i++) {
			Player p = players.get(i);
			p.user.WriteOne(table.handMessage(p.name)); // 손패는 본인에게만
		}
		giveItems();
		startTurn(startIdx);
	}

	// 살아 있는 사람마다 아이템 1개를 새로 준다. 안 쓴 지난 아이템은 여기서 사라진다 (rules.md 5장)
	private void giveItems() {
		for (int i = 0; i < players.size(); i++) {
			Player p = players.get(i);
			p.item = new Item(players.size());
			p.user.WriteOne(Protocol.ITEM + Protocol.SEP + p.item.getKind()); // 무엇을 받았는지는 본인에게만
		}
	}

	// from 위치부터 지금 턴 방향으로 차례로 보면서 손패가 남은 사람에게 턴을 준다
	private void startTurn(int from) {
		int holders = table.countHolders();
		if (holders == 0) { // 손패를 가진 사람이 없으면 라운드 종료 (rules.md 2.6)
			endRound();
			return;
		}
		turnIdx = findHolder(from);
		turnNo++;
		forceCheck = (holders == 1); // 손패를 가진 사람이 이 사람 1명뿐이면 강제 검사 (rules.md 2.5)
		state = STATE_TURN;

		Player p = players.get(turnIdx);
		String canDoubt = Protocol.NO;
		if (canDoubt(p))
			canDoubt = Protocol.YES;
		room.WriteAll(Protocol.TURN + Protocol.SEP + p.name + Protocol.SEP + turnNo + Protocol.SEP + canDoubt);
		if (forceCheck)
			room.WriteAll(Protocol.FORCE_CHECK + Protocol.SEP + p.name);

		stopTimer();
		timer = new TurnTimer(room, turnNo); // 스레드는 다시 start 할 수 없어서 턴마다 새로 만든다
		timer.start();
	}

	// from 위치부터 지금 방향으로 손패가 남은 첫 번째 사람의 위치. 아무도 없으면 -1
	// 턴을 줄 사람과 엿볼 사람을 같은 기준으로 찾으려고 따로 뺐다
	private int findHolder(int from) {
		int n = players.size();
		for (int i = 0; i < n; i++) {
			// 역방향이면 음수가 될 수 있어서 n을 더한 뒤 다시 나머지를 구한다
			int idx = ((from + i * direction) % n + n) % n;
			if (table.getHandCount(players.get(idx).name) > 0)
				return idx;
		}
		return -1;
	}

	// 테이블에 카드가 있고, 그 카드를 낸 사람이 본인이 아닐 때만 의심할 수 있다 (rules.md 2.2)
	private boolean canDoubt(Player p) {
		return table.hasLastPlay() && !p.name.equals(table.getLastPlayer());
	}

	// 카드를 낸 뒤의 처리 (직접 냈을 때, 시간 초과로 대신 냈을 때 공통)
	private void afterPlay(Player p) {
		stopTimer();
		room.WriteAll(table.playedMessage()); // 몇 장 냈는지만 방 전체에
		p.user.WriteOne(table.handMessage(p.name)); // 바뀐 손패는 본인에게만
		if (table.getHandCount(p.name) == 0)
			room.WriteAll(Protocol.SAFE + Protocol.SEP + p.name);

		if (forceCheck) { // 강제 검사에서 카드를 내면 의심 없이 바로 뒤집는다 (rules.md 2.5)
			room.WriteAll(table.revealMessage(null));
			boolean lie = table.isLie();
			table.clearLastPlay();
			if (lie) { // 가짜가 있으면 낸 사람이 당기고, 3초 뒤 라운드 종료
				pullRoulette(p, AFTER_END_ROUND);
				return;
			}
			endRound(); // 전부 진짜면 아무도 당기지 않으므로 바로 라운드 종료
			return;
		}
		startTurn(turnIdx + direction); // 지금 방향의 다음 사람
	}

	// 의심: 거짓이면 낸 사람, 진실이면 의심한 사람이 룰렛을 당긴다 (rules.md 2.3)
	private void doubt(Player p) {
		if (table.hasLastPlay() == false) {
			p.user.WriteOne(Protocol.ERROR + Protocol.SEP + "의심할 카드가 없습니다");
			return;
		}
		if (p.name.equals(table.getLastPlayer())) {
			p.user.WriteOne(Protocol.ERROR + Protocol.SEP + "자기가 낸 카드는 의심할 수 없습니다");
			return;
		}
		stopTimer();
		room.WriteAll(table.revealMessage(p.name));
		Player loser = p;
		if (table.isLie())
			loser = findPlayer(table.getLastPlayer());
		table.clearLastPlay();

		if (forceCheck) // 강제 검사에서 판정이 한 번 일어나면 3초 뒤 라운드 종료
			pullRoulette(loser, AFTER_END_ROUND);
		else // 3초 뒤 룰렛을 당긴 사람(탈락했으면 다음 사람)이 턴을 잡는다
			pullRoulette(loser, AFTER_START_IDX);
	}

	// 아이템 사용 (rules.md 5장). 턴 번호와 타이머는 그대로라서 이어서 카드를 내거나 의심할 수 있다
	private void useItem(Player p, String kind) {
		if (!kind.equals(p.item.getKind())) { // 받지 않은 아이템을 보내는 조작을 막는다
			p.user.WriteOne(Protocol.ERROR + Protocol.SEP + "가지고 있지 않은 아이템입니다");
			return;
		}
		if (p.item.isUsed()) {
			p.user.WriteOne(Protocol.ERROR + Protocol.SEP + "이번 라운드에는 이미 아이템을 썼습니다");
			return;
		}
		String peekResult = null; // 엿보기일 때만 채워지고 쓴 본인에게만 보낸다
		switch (kind) {
		case Protocol.RELOAD:
			p.roulette.reload(); // 새 실탄 위치는 서버만 가지므로 어떤 메시지에도 넣지 않는다
			break;
		case Protocol.REVERSE:
			direction = -direction; // 2명일 때도 똑같이 뒤집는다 (화면의 방향 표시와 맞추기 위해)
			break;
		case Protocol.PEEK:
			int targetIdx = findHolder(turnIdx + direction);
			if (targetIdx == turnIdx) { // 한 바퀴 돌아 나에게 왔으면 손패를 가진 다른 사람이 없다. 쓴 것으로 치지 않는다
				p.user.WriteOne(Protocol.ERROR + Protocol.SEP + "엿볼 사람이 없습니다");
				return;
			}
			String target = players.get(targetIdx).name;
			peekResult = Protocol.PEEK_RESULT + Protocol.SEP + target + Protocol.SEP + table.peekCard(target);
			break;
		}
		p.item.use();
		room.WriteAll(Protocol.ITEM_USED + Protocol.SEP + p.name + Protocol.SEP + kind); // 누가 무엇을 썼는지만 알린다
		if (peekResult != null)
			p.user.WriteOne(peekResult); // 엿본 카드는 본인에게만
	}

	// 고발 (rules.md 6장, 임동욱 추가). 맞히면 배신자는 역할을 잃고, 틀리면 고발한 사람이 룰렛을 당긴다
	private void accuse(Player p, String target) {
		if (traitor == null) {
			p.user.WriteOne(Protocol.ERROR + Protocol.SEP + "배신자 모드가 아닙니다");
			return;
		}
		String reason = traitor.checkAccuse(p.name, target, aliveNames());
		if (reason != null) {
			p.user.WriteOne(Protocol.ERROR + Protocol.SEP + reason);
			return;
		}
		stopTimer();
		String result = Protocol.FAIL;
		if (traitor.accuse(p.name, target))
			result = Protocol.SUCCESS;
		// 틀려도 진짜 배신자는 알리지 않는다
		room.WriteAll(Protocol.ACCUSE_RESULT + Protocol.SEP + p.name + Protocol.SEP + target + Protocol.SEP + result);
		if (result.equals(Protocol.FAIL)) { // 3초 뒤 고발한 사람의 턴을 다시 시작한다 (송민근 수정: 룰렛 대기)
			pullRoulette(p, AFTER_SAME_TURN);
			return;
		}
		// 고발한 사람의 턴을 새 턴 번호로 다시 시작한다. 룰렛에서 탈락했으면 그 자리의 다음 사람이 잡는다
		startTurn(turnIdx);
	}

	// 룰렛 당기기. 실탄 위치는 보내지 않고 결과와 당긴 횟수만 보낸다 (rules.md 3장)
	// 결과는 바로 보내고, 화면이 연출을 보여 주는 3초 동안 기다린 뒤 after에 정한 일을 한다 (afterRoulette)
	private void pullRoulette(Player p, int after) {
		pulledThisRound = true;
		String result = p.roulette.pull();
		room.WriteAll(Protocol.ROULETTE + Protocol.SEP + p.name + Protocol.SEP + result + Protocol.SEP
				+ p.roulette.getPullCount());
		startIdx = players.indexOf(p); // 다음 턴과 다음 라운드 첫 턴은 이 사람부터
		if (result.equals(Protocol.DEAD)) {
			removePlayer(p); // 서버 판단은 바로 바꾼다. startIdx가 지금 방향의 다음 사람으로 바뀐다
			pendingOut = p.name; // 탈락 알림(PLAYER_OUT)만 3초 뒤로 미룬다
		}
		state = STATE_ROULETTE_WAIT; // 기다리는 동안 들어온 게임 요청은 handle()에서 무시된다
		afterWait = after;
		new RouletteWait().start();
	}

	// 미뤄 둔 룰렛 탈락 알림이 있으면 방 전체에 보내고 비운다
	private void sendPendingOut() {
		if (pendingOut == null)
			return;
		room.WriteAll(Protocol.PLAYER_OUT + Protocol.SEP + pendingOut + Protocol.SEP + Protocol.OUT_ROULETTE);
		pendingOut = null;
	}

	// 라운드 종료: ROUND_END를 보내고 잠금 밖 스레드에서 3초 기다린 뒤 다음 라운드
	private void endRound() {
		stopTimer();
		if (pulledThisRound == false) // 아무도 룰렛을 당기지 않았으면 마지막 턴을 잡았던 사람부터 (rules.md 2.1)
			startIdx = turnIdx;
		state = STATE_ROUND_WAIT;
		room.WriteAll(Protocol.ROUND_END + Protocol.SEP + roundNo);
		new RoundWait().start();
	}

	// 살아 있는 사람이 1명 이하가 되거나 배신자가 이기면 게임 종료. 끝났으면 true
	private boolean checkGameOver() {
		String traitorName = Protocol.EMPTY; // 배신자 모드가 아니면 '-'. 배신자는 게임이 끝날 때 공개한다 (임동욱 추가)
		if (traitor != null)
			traitorName = traitor.getTraitorName();
		String winner = Protocol.EMPTY;
		String why = Protocol.WIN_LAST;
		if (traitor != null && traitor.isTraitorWin(aliveNames())) { // 목표가 먼저 빠지면 배신자 승리
			winner = traitorName;
			why = Protocol.WIN_TRAITOR;
		} else {
			if (players.size() > 1)
				return false;
			if (players.size() == 1)
				winner = players.get(0).name;
		}
		stopTimer();
		state = STATE_OVER;
		room.WriteAll(Protocol.GAME_OVER + Protocol.SEP + winner + Protocol.SEP + why + Protocol.SEP + traitorName);
		return true;
	}

	// ---------- 도움 메서드 ----------

	// 탈락하거나 나간 사람을 턴 순서에서 뺀다. 뒤 사람들이 한 칸씩 당겨지므로 위치 값도 맞춰 준다
	private void removePlayer(Player p) {
		int idx = players.indexOf(p);
		players.remove(idx);
		table.removePlayer(p.name); // 손패를 버리고, 직전에 낸 사람이면 테이블 더미도 비운다
		turnIdx = fixIndex(turnIdx, idx);
		startIdx = fixIndex(startIdx, idx);
	}

	// removed 자리가 빠진 뒤 pos가 가리켜야 할 자리를 돌려준다
	private int fixIndex(int pos, int removed) {
		int n = players.size();
		if (n == 0)
			return 0;
		if (removed < pos)
			pos--;
		else if (removed == pos && direction == -1)
			pos--; // 정방향은 뒤 사람이 이 자리로 당겨져 와서 그대로 두면 되지만, 역방향의 다음 사람은 한 칸 앞이다
		// 처음 사람의 앞은 맨 끝 사람, 맨 끝 사람의 뒤는 처음 사람
		return (pos + n) % n;
	}

	// 살아 있는 사람의 닉네임 목록 (턴 순서)
	private Vector<String> aliveNames() {
		Vector<String> names = new Vector<String>();
		for (int i = 0; i < players.size(); i++) {
			names.add(players.get(i).name);
		}
		return names;
	}

	private Player findPlayer(UserService user) {
		for (int i = 0; i < players.size(); i++) {
			if (players.get(i).user == user)
				return players.get(i);
		}
		return null;
	}

	private Player findPlayer(String name) {
		for (int i = 0; i < players.size(); i++) {
			if (players.get(i).name.equals(name))
				return players.get(i);
		}
		return null;
	}

	private void stopTimer() {
		if (timer != null)
			timer.stopTimer();
		timer = null;
	}

	// ROUND_END 후 3초를 기다리는 스레드
	// Room 잠금 안에서 sleep하면 그동안 방 전체가 멈추므로, 잠금 밖의 별도 스레드에서 기다린 뒤 Room을 부른다.
	class RoundWait extends Thread {
		public void run() {
			try {
				Thread.sleep(ROUND_WAIT_SECONDS * 1000);
			} catch (InterruptedException e) {
				return;
			}
			room.roundWaitDone(); // 잠금은 Room이 잡는다
		}
	}

	// ROULETTE 후 3초를 기다리는 스레드 (RoundWait와 같은 이유로 잠금 밖에서 기다린다)
	class RouletteWait extends Thread {
		public void run() {
			try {
				Thread.sleep(ROULETTE_WAIT_SECONDS * 1000);
			} catch (InterruptedException e) {
				return;
			}
			room.rouletteWaitDone(); // 잠금은 Room이 잡는다
		}
	}
}
