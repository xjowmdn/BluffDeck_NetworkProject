package server;

import java.util.Random;
import java.util.Vector;

import common.Protocol;

// 카드 분배, 내기 검사, 판정을 맡는 클래스 (F04, F05)
// 소켓을 쓰지 않아서 네트워크 없이 단독으로 테스트할 수 있다 (계획서 11장).
// 메시지는 문자열로 만들어 돌려주기만 하고, 실제 전송은 GameEngine이 한다.
// GameEngine이 Room 잠금 안에서만 부르므로 이 클래스에는 synchronized를 붙이지 않는다.
public class CardTable {

	public static final int HAND_SIZE = 5; // 라운드마다 받는 카드 수
	public static final int MAX_PLAY = 3; // 한 번에 낼 수 있는 최대 장수

	// 닉네임과 손패를 같은 번호 칸에 둔다 (names.get(i)의 손패 = hands.get(i))
	private Vector<String> names = new Vector<String>();
	private Vector<Vector<String>> hands = new Vector<Vector<String>>();
	private String tableCard = Protocol.GOLD; // 이번 라운드의 테이블 카드
	private Vector<String> lastCards = new Vector<String>(); // 직전에 낸 카드 (서버만 알고 있음)
	private String lastPlayer = null; // 직전에 낸 사람
	private Random random = new Random();

	// 라운드 시작: 덱을 새로 섞어 살아 있는 사람에게 5장씩 나눠 주고 테이블 카드를 정한다
	public void startRound(Vector<String> names) {
		Deck deck = new Deck();
		this.names.clear();
		hands.clear();
		for (int i = 0; i < names.size(); i++) {
			Vector<String> hand = new Vector<String>();
			for (int j = 0; j < HAND_SIZE; j++) {
				hand.add(deck.draw());
			}
			setHand(names.get(i), hand);
		}
		// 와일드는 테이블 카드가 될 수 없다 (rules.md 2.1)
		String[] kinds = { Protocol.GOLD, Protocol.SILVER, Protocol.BRONZE };
		tableCard = kinds[random.nextInt(kinds.length)];
		clearLastPlay();
	}

	// 카드 내기. 성공하면 null, 규칙에 맞지 않으면 화면에 띄울 사유를 돌려준다.
	// cardText 예: "GOLD,SILVER"
	public String play(String name, String cardText) {
		Vector<String> hand = getHand(name);
		if (hand == null)
			return "이번 라운드에 참가하고 있지 않습니다";
		if (cardText.trim().length() == 0)
			return "카드를 1~" + MAX_PLAY + "장 골라야 합니다";
		String[] cards = cardText.split(Protocol.LIST_SEP);
		if (cards.length > MAX_PLAY)
			return "카드를 1~" + MAX_PLAY + "장 골라야 합니다";

		// 같은 카드를 손패보다 많이 내는 조작을 막기 위해 복사본에서 한 장씩 지워 보며 검사한다
		Vector<String> rest = new Vector<String>(hand);
		for (int i = 0; i < cards.length; i++) {
			if (rest.remove(cards[i]) == false)
				return "손패에 없는 카드입니다";
		}

		setHand(name, rest);
		lastCards.clear();
		for (int i = 0; i < cards.length; i++) {
			lastCards.add(cards[i]);
		}
		lastPlayer = name;
		return null;
	}

	// 시간 초과: 손패 첫 번째 카드 1장을 대신 낸다 (rules.md 2.7)
	public void autoPlay(String name) {
		Vector<String> hand = getHand(name);
		if (hand != null && hand.size() > 0)
			play(name, hand.get(0));
	}

	// 직전에 낸 카드가 있어서 의심할 수 있는지
	public boolean hasLastPlay() {
		return lastPlayer != null;
	}

	public String getLastPlayer() {
		return lastPlayer;
	}

	// 판정: 테이블 카드도 와일드도 아닌 카드가 한 장이라도 있으면 거짓
	public boolean isLie() {
		for (int i = 0; i < lastCards.size(); i++) {
			String card = lastCards.get(i);
			if (!card.equals(tableCard) && !card.equals(Protocol.WILD))
				return true;
		}
		return false;
	}

	// 판정이 끝나면 테이블 위 카드 더미를 비운다
	public void clearLastPlay() {
		lastCards.clear();
		lastPlayer = null;
	}

	// 탈락하거나 나간 사람의 손패를 버린다. 직전에 낸 사람이면 더미도 비운다 (rules.md 7장)
	public void removePlayer(String name) {
		int idx = names.indexOf(name);
		if (idx >= 0) {
			names.remove(idx);
			hands.remove(idx);
		}
		if (name.equals(lastPlayer))
			clearLastPlay();
	}

	public String getTableCard() {
		return tableCard;
	}

	public int getHandCount(String name) {
		Vector<String> hand = getHand(name);
		if (hand == null)
			return 0;
		return hand.size();
	}

	// 손패 중 랜덤 1장을 알려 준다 (엿보기 아이템). 손패에서 빼지는 않는다. 손패가 없으면 null
	// 결과는 엿보기를 쓴 본인에게만 보내야 한다.
	public String peekCard(String name) {
		Vector<String> hand = getHand(name);
		if (hand == null || hand.size() == 0)
			return null;
		return hand.get(random.nextInt(hand.size()));
	}

	// 손패가 남아 있는 사람 수 (1명이면 강제 검사, 0명이면 라운드 종료)
	public int countHolders() {
		int count = 0;
		for (int i = 0; i < hands.size(); i++) {
			if (hands.get(i).size() > 0)
				count++;
		}
		return count;
	}

	// ---------- 메시지 만들기 (protocol.md 4장, 5장) ----------

	// ROUND_START|라운드번호|테이블카드 (S→방)
	public String roundStartMessage(int roundNo) {
		return Protocol.ROUND_START + Protocol.SEP + roundNo + Protocol.SEP + tableCard;
	}

	// HAND|카드,카드,... (S→본인). 다른 사람에게 보내면 안 된다.
	public String handMessage(String name) {
		Vector<String> hand = getHand(name);
		if (hand == null || hand.size() == 0)
			return Protocol.HAND + Protocol.SEP + Protocol.EMPTY;
		return Protocol.HAND + Protocol.SEP + join(hand);
	}

	// PLAYED|닉네임|장수|남은손패수 (S→방). 어떤 카드인지는 넣지 않는다.
	public String playedMessage() {
		return Protocol.PLAYED + Protocol.SEP + lastPlayer + Protocol.SEP + lastCards.size() + Protocol.SEP
				+ getHandCount(lastPlayer);
	}

	// REVEAL|낸사람|의심한사람|카드,카드,...|결과 (S→방). 강제 검사면 doubter에 null을 넣는다.
	public String revealMessage(String doubter) {
		String who = doubter;
		if (who == null)
			who = Protocol.EMPTY;
		String result = Protocol.TRUTH;
		if (isLie())
			result = Protocol.LIE;
		return Protocol.REVEAL + Protocol.SEP + lastPlayer + Protocol.SEP + who + Protocol.SEP + join(lastCards)
				+ Protocol.SEP + result;
	}

	// 이 사람의 손패. 이번 라운드에 없는 사람이면 null
	private Vector<String> getHand(String name) {
		int idx = names.indexOf(name);
		if (idx < 0)
			return null;
		return hands.get(idx);
	}

	// 손패를 넣거나 바꾼다
	private void setHand(String name, Vector<String> hand) {
		int idx = names.indexOf(name);
		if (idx < 0) {
			names.add(name);
			hands.add(hand);
		} else {
			hands.set(idx, hand);
		}
	}

	private String join(Vector<String> list) {
		String text = "";
		for (int i = 0; i < list.size(); i++) {
			if (i > 0)
				text += Protocol.LIST_SEP;
			text += list.get(i);
		}
		return text;
	}

	// 단독 테스트에서 정해진 손패와 테이블 카드로 시작하기 위한 메서드 (같은 패키지에서만 사용)
	void setRoundForTest(String tableCard, String name, String... cards) {
		this.tableCard = tableCard;
		Vector<String> hand = new Vector<String>();
		for (int i = 0; i < cards.length; i++) {
			hand.add(cards[i]);
		}
		setHand(name, hand);
	}
}
