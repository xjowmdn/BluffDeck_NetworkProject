package server;

import java.util.Vector;

import common.Protocol;

// CardTable 단독 테스트 (네트워크 없이 실행). 이 파일을 Java Application으로 실행하면 결과가 콘솔에 나온다.
public class CardTableTest {

	private static int fail = 0;

	private static void check(String label, Object actual, Object expected) {
		boolean ok = (expected == null) ? actual == null : expected.equals(actual);
		if (!ok)
			fail++;
		System.out.println((ok ? "통과 " : "실패 ") + label + " : " + actual);
	}

	public static void main(String[] args) {
		// 덱 구성: 20장, 금·은·동 6장씩, 와일드 2장
		Deck deck = new Deck();
		int gold = 0, silver = 0, bronze = 0, wild = 0;
		check("덱 장수", deck.size(), 20);
		while (deck.size() > 0) {
			String card = deck.draw();
			if (card.equals(Protocol.GOLD)) gold++;
			else if (card.equals(Protocol.SILVER)) silver++;
			else if (card.equals(Protocol.BRONZE)) bronze++;
			else if (card.equals(Protocol.WILD)) wild++;
		}
		check("덱 구성", gold + "," + silver + "," + bronze + "," + wild, "6,6,6,2");

		// 4명에게 나눠도 카드가 모자라지 않고, 테이블 카드는 와일드가 아니다
		Vector<String> names = new Vector<String>();
		names.add("동욱"); names.add("민근"); names.add("철수"); names.add("영희");
		CardTable table = new CardTable();
		table.startRound(names);
		check("4명 분배", table.getHandCount("영희"), 5);
		check("손패 가진 사람", table.countHolders(), 4);
		check("테이블 카드 와일드 아님", table.getTableCard().equals(Protocol.WILD), false);

		// 내기 검사
		table = new CardTable();
		table.setRoundForTest(Protocol.GOLD, "동욱", "GOLD", "WILD", "SILVER", "BRONZE", "GOLD");
		check("0장", table.play("동욱", ""), "카드를 1~3장 골라야 합니다");
		check("4장", table.play("동욱", "GOLD,GOLD,WILD,SILVER"), "카드를 1~3장 골라야 합니다");
		check("없는 카드", table.play("동욱", "XXX"), "손패에 없는 카드입니다");
		check("가진 것보다 많이", table.play("동욱", "WILD,WILD"), "손패에 없는 카드입니다");
		check("실패하면 손패 그대로", table.getHandCount("동욱"), 5);
		check("참가하지 않은 사람", table.play("민근", "GOLD"), "이번 라운드에 참가하고 있지 않습니다");
		check("의심할 카드 없음", table.hasLastPlay(), false);

		// 판정: 전부 진짜
		check("정상 내기", table.play("동욱", "GOLD,WILD"), null);
		check("손패 줄어듦", table.handMessage("동욱"), "HAND|SILVER,BRONZE,GOLD");
		check("PLAYED에 카드 없음", table.playedMessage(), "PLAYED|동욱|2|3");
		check("진실 판정", table.isLie(), false);
		check("REVEAL 진실", table.revealMessage("민근"), "REVEAL|동욱|민근|GOLD,WILD|TRUTH");

		// 판정: 한 장이라도 가짜면 거짓, 강제 검사는 의심한 사람 칸이 -
		check("거짓 내기", table.play("동욱", "SILVER,GOLD"), null);
		check("거짓 판정", table.isLie(), true);
		check("REVEAL 강제 검사", table.revealMessage(null), "REVEAL|동욱|-|SILVER,GOLD|LIE");
		table.clearLastPlay();
		check("판정 후 더미 비움", table.hasLastPlay(), false);

		// 시간 초과: 첫 번째 카드 1장
		table.autoPlay("동욱");
		check("시간 초과 대신 내기", table.playedMessage(), "PLAYED|동욱|1|0");
		check("손패 0장", table.handMessage("동욱"), "HAND|-");
		check("손패 가진 사람 0명", table.countHolders(), 0);

		// 직전에 낸 사람이 나가면 더미도 비움
		table.removePlayer("동욱");
		check("나간 사람 더미 비움", table.hasLastPlay(), false);

		System.out.println(fail == 0 ? "모두 통과" : fail + "개 실패");
	}
}
