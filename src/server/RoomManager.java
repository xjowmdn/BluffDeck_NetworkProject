package server;

import java.util.Vector;

import common.Protocol;

// 서버 전체의 방 목록을 관리한다 (방 만들기, 입장, 나가기, 방 목록 전송)
// 여러 클라이언트 스레드가 동시에 방을 만들거나 들어올 수 있으므로 방 목록을 바꾸는 메서드는 synchronized로 한다.
// 잠그는 순서는 항상 RoomManager → Room → UserService 순서로만 한다 (반대 순서로 잠그는 곳이 생기면 서로 기다리다 멈출 수 있음).
public class RoomManager {

	private BluffServer server; // 로비 전체 전송, 로그 출력에 사용
	private Vector<Room> rooms = new Vector<Room>();
	private int nextRoomNo = 1; // 다음에 만들 방 번호

	public RoomManager(BluffServer server) {
		this.server = server;
	}

	// ROOM_LIST|방1;방2;... (방이 없으면 ROOM_LIST|-)
	public synchronized String getRoomListMessage() {
		if (rooms.size() == 0)
			return Protocol.ROOM_LIST + Protocol.SEP + Protocol.EMPTY;
		String list = "";
		for (int i = 0; i < rooms.size(); i++) {
			if (i > 0)
				list += Protocol.ITEM_SEP;
			list += rooms.get(i).getListItem();
		}
		return Protocol.ROOM_LIST + Protocol.SEP + list;
	}

	// 방 목록이 바뀌었을 때 로비에 있는 사람 모두에게 새 목록을 보낸다 (S→로비)
	public synchronized void sendListToLobby() {
		server.WriteLobby(getRoomListMessage());
	}

	// ROOM_CREATE|방이름. 만든 사람은 방장으로 바로 입장한다.
	public synchronized void createRoom(UserService user, String roomName) {
		roomName = roomName.trim();
		String reason = checkRoomName(roomName);
		if (reason == null && user.getRoom() != null)
			reason = "이미 방에 들어가 있습니다";
		if (reason != null) {
			user.WriteOne(Protocol.ROOM_JOIN_FAIL + Protocol.SEP + reason);
			return;
		}
		Room room = new Room(nextRoomNo, roomName, this);
		nextRoomNo++;
		rooms.add(room);
		server.AppendText(user.getUserName() + " 방 만들기: " + room.getRoomNo() + "번 " + roomName);
		enter(user, room);
	}

	// ROOM_JOIN|방번호
	public synchronized void joinRoom(UserService user, String roomNoText) {
		Room room = null;
		try {
			room = findRoom(Integer.parseInt(roomNoText.trim()));
		} catch (NumberFormatException e) {
			// 숫자가 아니면 없는 방으로 처리
		}
		String reason = null;
		if (user.getRoom() != null)
			reason = "이미 방에 들어가 있습니다";
		else if (room == null)
			reason = "없는 방입니다";
		else if (room.isPlaying())
			reason = "이미 게임 중인 방입니다";
		else if (room.getUserCount() >= Room.MAX_USER)
			reason = "방이 가득 찼습니다";
		if (reason != null) {
			user.WriteOne(Protocol.ROOM_JOIN_FAIL + Protocol.SEP + reason);
			return;
		}
		enter(user, room);
	}

	// 입장 처리 (만들기, 입장 공통)
	private void enter(UserService user, Room room) {
		room.addUser(user);
		user.setRoom(room);
		user.WriteOne(Protocol.ROOM_JOIN_OK + Protocol.SEP + room.getRoomNo() + Protocol.SEP + room.getRoomName());
		room.WriteAll(room.getInfoMessage()); // 방 안 사람들의 참가자 목록 갱신
		sendListToLobby(); // 로비 사람들의 인원 수 갱신
	}

	// ROOM_LEAVE, 그리고 접속이 끊겼을 때(logout)도 부른다
	public synchronized void leaveRoom(UserService user) {
		Room room = user.getRoom();
		if (room == null) // 방에 없으면 할 일이 없다
			return;
		boolean wasPlaying = room.isPlaying(); // 이 사람이 나가서 게임이 끝나는지 알아보려고 미리 기억한다
		room.removeUser(user);
		user.setRoom(null);
		if (room.getUserCount() == 0) { // 빈 방은 지운다
			rooms.remove(room);
			server.AppendText(room.getRoomNo() + "번 방 삭제");
		} else if (wasPlaying == false || room.isPlaying()) { // 게임이 방금 끝났으면 Room.endGame()에서 이미 보냈다
			room.WriteAll(room.getInfoMessage()); // 남은 사람들에게 목록(바뀐 방장 포함) 갱신
		}
		sendListToLobby();
	}

	private Room findRoom(int roomNo) {
		for (int i = 0; i < rooms.size(); i++) {
			if (rooms.get(i).getRoomNo() == roomNo)
				return rooms.get(i);
		}
		return null;
	}

	// 방 이름 검사 (닉네임 검사와 같은 방식, protocol.md 0.2). 통과하면 null
	private String checkRoomName(String name) {
		if (name.length() == 0)
			return "방 이름을 입력하세요";
		if (name.length() > Protocol.ROOM_NAME_MAX)
			return "방 이름은 " + Protocol.ROOM_NAME_MAX + "자 이하로 입력하세요";
		if (name.contains(Protocol.SEP) || name.contains(Protocol.LIST_SEP) || name.contains(Protocol.ITEM_SEP))
			return "방 이름에 | , ; 는 쓸 수 없습니다";
		if (name.equals(Protocol.EMPTY))
			return "방 이름으로 - 는 쓸 수 없습니다";
		return null;
	}
}
