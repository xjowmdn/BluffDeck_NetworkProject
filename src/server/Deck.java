package server;

import java.util.Collections;
import java.util.Vector;

import common.Protocol;

// 카드 20장 덱 (금화·은화·동화 각 6장 + 와일드 2장, rules.md 1장)
// 라운드마다 새로 만들면 다시 섞인 20장이 된다.
public class Deck {

	public static final int SAME_CARD = 6; // 금화·은화·동화 각각의 장수
	public static final int WILD_CARD = 2; // 와일드 장수

	private Vector<String> cards = new Vector<String>();

	public Deck() {
		for (int i = 0; i < SAME_CARD; i++) {
			cards.add(Protocol.GOLD);
			cards.add(Protocol.SILVER);
			cards.add(Protocol.BRONZE);
		}
		for (int i = 0; i < WILD_CARD; i++) {
			cards.add(Protocol.WILD);
		}
		Collections.shuffle(cards);
	}

	// 맨 뒤의 카드를 한 장 뽑는다
	public String draw() {
		return cards.remove(cards.size() - 1);
	}

	public int size() {
		return cards.size();
	}
}
