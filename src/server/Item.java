package server;

import java.util.Random;

import common.Protocol;

// 플레이어 한 명이 한 라운드에 받은 아이템 1개 (rules.md 5장)
// 종류만 가지고 있고, 실제 효과는 턴과 룰렛을 아는 GameEngine이 처리한다.
public class Item {

	private static Random random = new Random(); // 아이템마다 새로 만들 필요가 없어서 같이 쓴다
	private String kind; // PEEK, REVERSE, RELOAD 중 하나

	// aliveCount: 라운드 시작 때 살아 있는 사람 수
	public Item(int aliveCount) {
		String[] kinds = { Protocol.PEEK, Protocol.RELOAD, Protocol.REVERSE };
		int count = kinds.length;
		if (aliveCount == 2) // 2명이면 순서를 뒤집어도 같으므로 맨 뒤의 역회전을 빼고 뽑는다
			count--;
		kind = kinds[random.nextInt(count)];
	}

	public String getKind() {
		return kind;
	}
}
