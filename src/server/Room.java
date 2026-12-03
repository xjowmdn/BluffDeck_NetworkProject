package server;

import java.util.Vector;

import common.Protocol;

// 게임 방 하나
// 방에 들어온 사람 목록(입장 순서)과 방 설정(배신자 모드), 게임 중인지를 가진다.
// 방에 들어오고 나가는 것은 RoomManager가 처리하고, 이 클래스는 방 안의 상태와 방 전체 전송을 맡는다.
public class Room {

	public static final int MAX_USER = 4; // 최대 인원 (rules.md 1장)

	private int roomNo; // 방 번호 (1부터 차례로)
	private String roomName;
	private Vector<UserService> users = new Vector<UserService>(); // 입장 순서. 0번이 방장
	private boolean traitorMode = false;
	private boolean playing = false; // 게임 중이면 true (새로 들어올 수 없음)
	private RoomManager roomManager; // 게임이 끝났을 때 로비 목록을 갱신하기 위해 받아 둔다
	private GameEngine game = null;

	public Room(int roomNo, String roomName, RoomManager roomManager) {
		this.roomNo = roomNo;
		this.roomName = roomName;
		this.roomManager = roomManager;
	}

	public int getRoomNo() {
		return roomNo;
	}

	public String getRoomName() {
		return roomName;
	}

	public synchronized int getUserCount() {
		return users.size();
	}

	public synchronized boolean isPlaying() {
		return playing;
	}

	public synchronized boolean isTraitorMode() {
		return traitorMode;
	}

	// 방장 = 가장 먼저 들어와 있는 사람
	public synchronized UserService getHost() {
		if (users.size() == 0)
			return null;
		return users.get(0);
	}

	// 방에 있는 사람 목록을 복사해서 돌려준다 (턴 순서 = 입장 순서)
	// 복사본을 주는 이유: 받은 쪽이 목록을 도는 동안 다른 스레드가 원래 목록을 바꿔도 꼬이지 않게
	public synchronized Vector<UserService> getUsers() {
		return new Vector<UserService>(users);
	}

	// RoomManager에서만 부른다
	synchronized void addUser(UserService user) {
		users.add(user);
	}

	// RoomManager에서만 부른다. 나간 사람이 방장이었으면 다음 사람이 자동으로 방장이 된다(0번).
	synchronized void removeUser(UserService user) {
		users.remove(user);
		if (playing) { game.playerLeft(user); finishIfOver(); }
	}

	// 방 안의 모든 사람에게 전송
	public synchronized void WriteAll(String msg) {
		for (int i = 0; i < users.size(); i++) {
			users.get(i).WriteOne(msg);
		}
	}

	// 채팅(CHAT)·이모티콘(EMOJI)을 방 전체에 보낸다. 게임 중에도, 탈락해 관전 중이어도 쓸 수 있다
	public synchronized void chat(UserService user, String cmd, String text) {
		if (cmd.equals(Protocol.CHAT)) {
			text = text.trim();
			if (text.length() == 0)
				return; // 빈 채팅은 조용히 무시
			if (text.length() > Protocol.CHAT_MAX) {
				user.WriteOne(Protocol.ERROR + Protocol.SEP + "채팅은 " + Protocol.CHAT_MAX + "자까지 보낼 수 있습니다");
				return;
			}
			WriteAll(Protocol.CHAT_MSG + Protocol.SEP + user.getUserName() + Protocol.SEP + text);
		} else {
			int no = -1;
			try {
				no = Integer.parseInt(text.trim());
			} catch (NumberFormatException e) {
				// 숫자가 아니면 no가 -1로 남아 바로 아래에서 거절된다
			}
			if (no < 0 || no >= Protocol.EMOJI_COUNT) {
				user.WriteOne(Protocol.ERROR + Protocol.SEP + "없는 이모티콘입니다");
				return;
			}
			WriteAll(Protocol.EMOJI_MSG + Protocol.SEP + user.getUserName() + Protocol.SEP + no);
		}
	}

	// ROOM_INFO|방장|배신자모드|닉1,닉2,...
	public synchronized String getInfoMessage() {
		String names = "";
		for (int i = 0; i < users.size(); i++) {
			if (i > 0)
				names += Protocol.LIST_SEP;
			names += users.get(i).getUserName();
		}
		String host = Protocol.EMPTY;
		if (users.size() > 0)
			host = users.get(0).getUserName();
		String mode = Protocol.OFF;
		if (traitorMode)
			mode = Protocol.ON;
		return Protocol.ROOM_INFO + Protocol.SEP + host + Protocol.SEP + mode + Protocol.SEP + names;
	}

	// ROOM_LIST 안에 들어갈 한 칸: 방번호,방이름,현재인원,최대인원,상태
	public synchronized String getListItem() {
		String state = Protocol.WAIT;
		if (playing)
			state = Protocol.PLAYING;
		return roomNo + Protocol.LIST_SEP + roomName + Protocol.LIST_SEP + users.size() + Protocol.LIST_SEP + MAX_USER
				+ Protocol.LIST_SEP + state;
	}

	// TRAITOR_MODE|ON 또는 OFF. 방장만 바꿀 수 있다. 실패하면 사유, 성공하면 null
	public synchronized String setTraitorMode(UserService user, String value) {
		if (users.size() == 0 || users.get(0) != user)
			return "방장만 설정할 수 있습니다";
		if (playing)
			return "게임 중에는 바꿀 수 없습니다";
		traitorMode = value.equals(Protocol.ON);
		WriteAll(getInfoMessage());
		return null;
	}

	// GAME_START. 방장만, 2명 이상일 때만 시작한다. 실패하면 사유, 성공하면 null
	public synchronized String startGame(UserService user) {
		if (users.size() == 0 || users.get(0) != user)
			return "방장만 시작할 수 있습니다";
		if (playing)
			return "이미 게임 중입니다";
		if (users.size() < 2)
			return "2명 이상이어야 시작할 수 있습니다";
		playing = true;

		// GAME_STARTED|닉1,닉2,... (턴 순서 = 입장 순서)
		String names = "";
		for (int i = 0; i < users.size(); i++) {
			if (i > 0)
				names += Protocol.LIST_SEP;
			names += users.get(i).getUserName();
		}
		WriteAll(Protocol.GAME_STARTED + Protocol.SEP + names);
		game = new GameEngine(this);
		game.start();
		return null;
	}

	// ---------- 게임 진행 연결 ----------
	// GameEngine은 자기 잠금 없이 항상 Room 잠금 안에서만 실행된다.
	// 잠금 순서가 RoomManager → Room 이므로 Room 잠금 안에서 RoomManager를 부르면 서로 기다리다 멈출 수 있다.
	// 그래서 바깥 메서드에는 synchronized를 붙이지 않고, 잠금이 풀린 뒤에 로비 목록을 갱신한다.
	// Room 잠금 안에서는 Thread.sleep을 쓰면 안 된다 (그동안 이 방의 입력과 타이머가 모두 멈춘다).

	// PLAY, DOUBT, USE_ITEM 처리 (UserService에서 부름)
	public void gameAction(UserService user, String[] args) {
		if (gameActionLocked(user, args)) // 이 요청으로 게임이 끝났으면
			roomManager.sendListToLobby();
	}

	private synchronized boolean gameActionLocked(UserService user, String[] args) {
		if (playing == false) {
			user.WriteOne(Protocol.ERROR + Protocol.SEP + "게임 중이 아닙니다");
			return false;
		}
		game.handle(user, args);
		return finishIfOver();
	}

	// 타이머 1초마다 호출 (TurnTimer.tick에서 부름)
	public void timerTick(int turnNo, int remain) {
		if (timerTickLocked(turnNo, remain))
			roomManager.sendListToLobby();
	}

	private synchronized boolean timerTickLocked(int turnNo, int remain) {
		if (playing == false) // 게임이 이미 끝난 뒤에 늦게 온 타이머는 무시
			return false;
		game.onTimer(turnNo, remain);
		return finishIfOver();
	}

	// 턴 시간 초과 (TurnTimer.timeout에서 부름)
	// 강제 검사 중 시간 초과로 게임이 끝날 수 있어서 게임 명령과 똑같이 처리한다.
	public void timerTimeout(int turnNo) {
		if (timerTimeoutLocked(turnNo))
			roomManager.sendListToLobby();
	}

	private synchronized boolean timerTimeoutLocked(int turnNo) {
		if (playing == false)
			return false;
		game.onTimeout(turnNo);
		return finishIfOver();
	}

	// ROUND_END 후 잠금 밖에서 기다리던 스레드가 대기를 마치고 부른다
	public void roundWaitDone() {
		if (roundWaitDoneLocked())
			roomManager.sendListToLobby();
	}

	private synchronized boolean roundWaitDoneLocked() {
		if (playing == false) // 기다리는 동안 게임이 끝났으면 무시
			return false;
		game.nextRound();
		return finishIfOver();
	}

	// ROULETTE 후 잠금 밖에서 기다리던 스레드가 대기를 마치고 부른다 (송민근 추가)
	public void rouletteWaitDone() {
		if (rouletteWaitDoneLocked())
			roomManager.sendListToLobby();
	}

	private synchronized boolean rouletteWaitDoneLocked() {
		if (playing == false) // 기다리는 동안 게임이 끝났으면 무시
			return false;
		game.afterRoulette();
		return finishIfOver();
	}

	// GameEngine 호출이 끝날 때마다 확인한다. 게임이 끝났으면 대기 상태로 돌리고 true를 돌려준다.
	private boolean finishIfOver() {
		if (playing && game.isOver()) { endGame(); return true; }
		return false;
	}

	// 게임 종료 처리: 대기 상태로 돌아가고 대기실 정보를 다시 보낸다
	private void endGame() {
		playing = false;
		game = null;
		WriteAll(getInfoMessage());
	}
}
