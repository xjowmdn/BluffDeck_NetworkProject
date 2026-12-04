package server;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.SocketAddress;
import java.util.Vector;

import common.Protocol;

// UDP 패킷을 받아서 같은 방 사람에게 전해 주는 스레드 (F15 음성채팅, protocol.md 12장)
// TCP는 사람마다 소켓과 스레드(UserService)가 있지만, UDP는 연결이 없어서 소켓 하나로 모든 사람의 패킷을 받는다.
public class UdpServer extends Thread {

	private static final int BUF_SIZE = 1024; // 받을 패킷의 최대 크기 (수업 실습 자료 19와 같음)

	private BluffServer server; // 번호로 사용자를 찾기 위해 받아 둔다
	private DatagramSocket socket;

	public UdpServer(BluffServer server, DatagramSocket socket) {
		this.server = server;
		this.socket = socket;
	}

	public void run() {
		byte[] buffer = new byte[BUF_SIZE];
		while (true) {
			try {
				// 패킷 객체는 매번 새로 만든다. 다시 쓰면 앞 패킷의 길이가 남아서 다음 패킷이 잘릴 수 있다
				DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
				socket.receive(packet); // 패킷이 올 때까지 여기서 기다린다
				handle(packet);
			} catch (IOException e) {
				if (socket.isClosed())
					return;
				// 받는 사람이 막 꺼졌을 때 등. 한 패킷이 잘못돼도 다른 사람의 음성은 계속 전한다
			}
		}
	}

	// 패킷 하나 처리: 종류(byte) + 번호(int) + 내용. 너무 짧은 패킷이면 readInt에서 IOException이 나서 버려진다
	private void handle(DatagramPacket packet) throws IOException {
		DataInputStream in = new DataInputStream(
				new ByteArrayInputStream(packet.getData(), packet.getOffset(), packet.getLength()));
		int type = in.readByte();
		int key = in.readInt();
		UserService user = server.findUser(key);
		if (user == null) // 로그인한 사람의 번호가 아니면 버린다
			return;
		// 공유기를 거치면 클라이언트가 아는 자기 주소와 다르므로, 패킷이 실제로 온 주소로 보낸다 (계획서 11장)
		user.setUdpAddress(packet.getSocketAddress());

		if (type == Protocol.UDP_VOICE) {
			byte[] sound = new byte[in.available()]; // 남은 바이트가 모두 소리
			in.readFully(sound);
			relayVoice(user, sound);
		} else if (type == Protocol.UDP_HOVER) { // 손 움직임 (F16, 송민근 추가)
			relayHover(user, in.readUnsignedByte()); // 칸은 0~255로 읽는다. readByte면 255가 -1이 된다
		}
		// UDP_HELLO는 주소만 저장하면 끝
	}

	// 같은 방의 다른 사람에게 음성을 전한다. 번호는 빼고 말한 사람의 닉네임을 넣는다
	private void relayVoice(UserService user, byte[] sound) throws IOException {
		// 16비트 소리는 2바이트가 값 하나라서 홀수면 잘못된 패킷이다
		if (sound.length == 0 || sound.length > Protocol.VOICE_BYTES || sound.length % 2 != 0)
			return;
		Room room = user.getRoom();
		if (room == null) // 로비에는 음성채팅이 없다
			return;
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		DataOutputStream out = new DataOutputStream(bytes);
		out.writeByte(Protocol.UDP_VOICE);
		out.writeUTF(user.getUserName());
		out.write(sound);
		sendOthers(room, user, bytes.toByteArray());
	}

	// 같은 방의 다른 사람에게 손 움직임(손패 칸 번호)을 전한다 (F16, 송민근 추가)
	// 카드 종류는 받지도 보내지도 않는다. 칸 번호만으로는 무슨 카드인지 알 수 없다
	private void relayHover(UserService user, int cell) throws IOException {
		if ((cell < 0 || cell >= CardTable.HAND_SIZE) && cell != Protocol.HOVER_NONE) // 손패 칸 번호가 아니면 버린다
			return;
		Room room = user.getRoom();
		if (room == null || room.isPlaying() == false) // 손패는 게임 중에만 있다
			return;
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		DataOutputStream out = new DataOutputStream(bytes);
		out.writeByte(Protocol.UDP_HOVER);
		out.writeUTF(user.getUserName()); // 음성과 같이 번호는 빼고 닉네임을 넣는다
		out.writeByte(cell);
		sendOthers(room, user, bytes.toByteArray());
	}

	// 같은 방에서 보낸 사람을 뺀 모두에게 패킷을 보낸다 (송민근 추가: relayVoice의 보내는 부분을 나눠 손 움직임도 같이 씀)
	private void sendOthers(Room room, UserService user, byte[] data) {
		Vector<UserService> users = room.getUsers(); // 복사본이라 방을 잠그지 않고 보낼 수 있다
		for (int i = 0; i < users.size(); i++) {
			UserService other = users.get(i);
			if (other == user) // 내 목소리는 나에게 다시 보내지 않는다
				continue;
			SocketAddress address = other.getUdpAddress();
			if (address == null) // 아직 HELLO가 오지 않은 사람
				continue;
			try {
				socket.send(new DatagramPacket(data, data.length, address));
			} catch (IOException e) {
				// 한 사람에게 못 보내도 나머지 사람에게는 보낸다
			}
		}
	}
}
