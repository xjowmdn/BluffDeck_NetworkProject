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

	public Room(int roomNo, String roomName) {
		this.roomNo = roomNo;
		this.roomName = roomName;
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
		// TODO 12주차: 게임 중이면 GameEngine에 알리기 (game.playerLeft(user))
	}

	// 방 안의 모든 사람에게 전송
	public synchronized void WriteAll(String msg) {
		for (int i = 0; i < users.size(); i++) {
			users.get(i).WriteOne(msg);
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
		// TODO 12주차: 여기서 GameEngine을 만들고 시작한다 (game = new GameEngine(this); game.start();)
		return null;
	}
}
