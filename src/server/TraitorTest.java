package server;

import java.util.Vector;

// Traitor 단독 테스트 (네트워크 없이 실행). 이 파일을 Java Application으로 실행하면 결과가 콘솔에 나온다.
public class TraitorTest {

	private static int fail = 0;

	private static void check(String label, Object actual, Object expected) {
		boolean ok = (expected == null) ? actual == null : expected.equals(actual);
		if (!ok)
			fail++;
		System.out.println((ok ? "통과 " : "실패 ") + label + " : " + actual);
	}

	private static Vector<String> list(String... names) {
		Vector<String> v = new Vector<String>();
		for (int i = 0; i < names.length; i++) {
			v.add(names[i]);
		}
		return v;
	}

	public static void main(String[] args) {
		Vector<String> all = list("동욱", "민근", "철수");

		// 랜덤으로 정해도 배신자 본인이 목표가 되는 일은 없다 (1000번 확인)
		boolean selfTarget = false;
		for (int i = 0; i < 1000; i++) {
			Traitor t = new Traitor(all);
			String role = t.roleMessage(t.getTraitorName()); // ROLE|TRAITOR|목표
			if (role.endsWith("|" + t.getTraitorName()))
				selfTarget = true;
		}
		check("배신자 본인은 목표가 아님", selfTarget, false);

		// 배신자 동욱, 목표 철수로 정해 두고 확인
		Traitor t = new Traitor("동욱", "철수");
		check("배신자 역할 메시지", t.roleMessage("동욱"), "ROLE|TRAITOR|철수");
		check("일반 역할 메시지", t.roleMessage("민근"), "ROLE|NORMAL|-");

		// 승리 조건
		check("모두 살아 있으면 승리 아님", t.isTraitorWin(all), false);
		check("목표가 빠지면 배신자 승리", t.isTraitorWin(list("동욱", "민근")), true);
		check("배신자가 먼저 빠지면 승리 아님", t.isTraitorWin(list("민근")), false);

		// 고발 검사
		check("자기 자신 고발", t.checkAccuse("민근", "민근", all), "자기 자신은 고발할 수 없습니다");
		check("탈락한 사람 고발", t.checkAccuse("민근", "영희", all), "살아 있는 사람만 고발할 수 있습니다");
		check("정상 고발", t.checkAccuse("민근", "철수", all), null);

		// 틀린 고발 → 다시 고발 불가
		check("틀린 고발", t.accuse("철수", "민근"), false);
		check("두 번째 고발", t.checkAccuse("철수", "동욱", all), "고발은 게임당 한 번만 할 수 있습니다");

		// 맞힌 고발 → 배신자는 역할을 잃고, 목표가 빠져도 이기지 못한다
		check("맞힌 고발", t.accuse("민근", "동욱"), true);
		check("들킨 뒤 목표가 빠져도 승리 아님", t.isTraitorWin(list("동욱", "민근")), false);
		check("들킨 배신자를 다시 고발하면 실패", t.accuse("동욱", "동욱"), false);
		check("게임 끝에 공개할 배신자", t.getTraitorName(), "동욱");

		System.out.println(fail == 0 ? "모두 통과" : fail + "개 실패");
	}
}
