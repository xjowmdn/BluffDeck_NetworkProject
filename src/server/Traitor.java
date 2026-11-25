package server;

import java.util.Random;
import java.util.Vector;

import common.Protocol;

// 배신자 모드 (F09, rules.md 6장)
// 누가 배신자이고 목표가 누구인지는 서버만 가지고 있는다. 본인에게 보내는 ROLE 말고는 어떤 메시지에도 넣지 않는다.
// GameEngine이 Room 잠금 안에서만 부르므로 이 클래스에는 synchronized를 붙이지 않는다.
public class Traitor {

	public static final int MIN_PLAYERS = 3; // 배신자 모드가 적용되는 최소 인원

	private String traitorName; // 배신자
	private String targetName; // 배신자의 목표 (배신자 본인은 될 수 없음)
	private boolean exposed = false; // 고발당해 역할을 잃었는지
	private Vector<String> accused = new Vector<String>(); // 이미 고발한 사람 (게임당 1회)

	// 게임 시작 때 배신자 1명과 목표 1명을 랜덤으로 정한다
	public Traitor(Vector<String> names) {
		Random random = new Random();
		int t = random.nextInt(names.size());
		int g = random.nextInt(names.size() - 1); // 배신자를 뺀 나머지 중에서 고른다
		if (g >= t)
			g++;
		traitorName = names.get(t);
		targetName = names.get(g);
	}

	// 단독 테스트에서 배신자와 목표를 정해 두고 시작하기 위한 생성자 (같은 패키지에서만 사용)
	Traitor(String traitorName, String targetName) {
		this.traitorName = traitorName;
		this.targetName = targetName;
	}

	// ROLE|역할|목표 (S→본인). 일반 플레이어에게도 보내서 메시지가 왔는지로 배신자를 추측할 수 없게 한다
	public String roleMessage(String name) {
		if (name.equals(traitorName))
			return Protocol.ROLE + Protocol.SEP + Protocol.TRAITOR + Protocol.SEP + targetName;
		return Protocol.ROLE + Protocol.SEP + Protocol.NORMAL + Protocol.SEP + Protocol.EMPTY;
	}

	// 고발할 수 있는지 검사. 문제가 없으면 null, 있으면 화면에 띄울 사유
	public String checkAccuse(String accuser, String target, Vector<String> alive) {
		if (accused.contains(accuser))
			return "고발은 게임당 한 번만 할 수 있습니다";
		if (target.equals(accuser))
			return "자기 자신은 고발할 수 없습니다";
		if (!alive.contains(target))
			return "살아 있는 사람만 고발할 수 있습니다";
		return null;
	}

	// 고발 판정. 맞히면 true이고 배신자는 역할을 잃는다. 이미 들킨 배신자를 다시 고발하면 틀린 것으로 본다
	public boolean accuse(String accuser, String target) {
		accused.add(accuser);
		if (exposed == false && target.equals(traitorName)) {
			exposed = true;
			return true;
		}
		return false;
	}

	// 배신자 승리: 들키지 않은 배신자가 살아 있는데 목표가 먼저 빠졌을 때 (탈락, 연결 끊김 모두)
	public boolean isTraitorWin(Vector<String> alive) {
		return exposed == false && alive.contains(traitorName) && !alive.contains(targetName);
	}

	// 게임이 끝날 때 GAME_OVER에 넣어 공개한다
	public String getTraitorName() {
		return traitorName;
	}
}
