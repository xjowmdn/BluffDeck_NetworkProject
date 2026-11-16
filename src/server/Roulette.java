package server;

import java.util.Random;

import common.Protocol;

// 플레이어 한 명의 러시안룰렛 실린더 (rules.md 3장)
// 6칸 중 한 칸에 실탄이 있고, 당길 때마다 다음 칸으로 넘어간다.
// 실탄 위치는 서버만 알아야 하므로 꺼내는 메서드를 만들지 않는다.
public class Roulette {

	public static final int CHAMBER = 6; // 실린더 칸 수

	private Random random = new Random();
	private int bulletPos; // 실탄 위치 (0~5). 서버만 가지는 값
	private int pullCount; // 지금까지 당긴 횟수 (탈락한 당김도 포함)

	public Roulette() {
		reload(); // 처음 만들 때도 실탄 위치를 정하고 횟수를 0으로 두는 것은 같다
	}

	// 방아쇠를 한 번 당긴다. 결과는 Protocol.ALIVE("SAFE") 또는 Protocol.DEAD
	public String pull() {
		boolean hit = (pullCount == bulletPos); // 이번 칸에 실탄이 있는지 먼저 확인
		pullCount++; // 결과와 상관없이 이번 당김을 횟수에 포함
		if (hit) {
			return Protocol.DEAD;
		}
		return Protocol.ALIVE;
	}

	// 실탄 위치를 다시 정하고 당긴 횟수를 0으로 되돌린다 (RELOAD 아이템)
	public void reload() {
		bulletPos = random.nextInt(CHAMBER); // 0~5 중 하나
		pullCount = 0;
	}

	// 이번을 포함한 총 당긴 횟수. ROULETTE 메시지에 넣어 클라이언트에 보내는 값
	public int getPullCount() {
		return pullCount;
	}
}
