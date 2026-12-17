package server;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.net.SocketAddress;

import common.Protocol;

// 클라이언트 한 명마다 하나씩 만들어지는 스레드
// run()의 readUTF()에서 기다리다가 메시지가 오면 명령어를 보고 처리한다.
public class UserService extends Thread {

	private BluffServer server; // 로그 출력, 접속자 목록, WriteAll을 쓰기 위해 받아 둔다
	private Socket socket; // 이 클라이언트와 연결된 소켓
	private DataInputStream dis;
	private DataOutputStream dos;
	private String userName = null; // 로그인 전에는 null, LOGIN_OK를 보내면 닉네임이 들어간다
	// 들어가 있는 방 (로비에 있으면 null) - 임동욱 추가
	// RoomManager가 바꾸고 다른 스레드(WriteLobby)가 읽으므로 volatile
	private volatile Room room = null;
	private int udpKey; // UDP 패킷에서 나를 알아보는 번호 (F15, 임동욱 추가)
	// UDP 패킷이 온 주소. 아직 받지 못했으면 null. UdpServer 스레드만 쓰고 읽는다 (임동욱 추가)
	private SocketAddress udpAddress = null;

	public UserService(BluffServer server, Socket socket) throws IOException {
		this.server = server;
		this.socket = socket;
		// 소켓에서 스트림을 꺼내 readUTF / writeUTF를 쓸 수 있게 감싼다
		dis = new DataInputStream(socket.getInputStream());
		dos = new DataOutputStream(socket.getOutputStream());
	}

	public String getUserName() {
		return userName;
	}

	// BluffServer.addUser() 안에서 닉네임 검사를 통과했을 때만 부른다
	public void setUserName(String userName) {
		this.userName = userName;
	}

	public Room getRoom() {
		return room;
	}

	// RoomManager에서 입장·퇴장할 때만 부른다
	public void setRoom(Room room) {
		this.room = room;
	}

	// ---------- UDP (임동욱 추가) ----------
	public int getUdpKey() {
		return udpKey;
	}

	// BluffServer.addUser() 안에서 목록에 넣기 전에 부른다
	public void setUdpKey(int udpKey) {
		this.udpKey = udpKey;
	}

	public SocketAddress getUdpAddress() {
		return udpAddress;
	}

	public void setUdpAddress(SocketAddress udpAddress) {
		this.udpAddress = udpAddress;
	}

	// 로그에 찍을 이름 (로그인 전이면 IP:포트)
	private String who() {
		if (userName != null)
			return userName;
		return socket.getInetAddress().getHostAddress() + ":" + socket.getPort();
	}

	public void run() {
		while (true) {
			try {
				String msg = dis.readUTF(); // 메시지가 올 때까지 여기서 기다린다
				server.AppendText("[받음] " + who() + " : " + msg);

				String[] args = msg.split(Protocol.SEP_REGEX); // "명령어|인자1|인자2" 를 | 기준으로 나눈다
				if (args.length == 0) // "|" 만 온 경우 split 결과가 빈 배열이다 (임동욱 추가)
					continue;

				// 로그인 전에는 LOGIN 말고 다른 요청은 받지 않는다
				if (userName == null && !args[0].equals(Protocol.LOGIN)) {
					WriteOne(Protocol.ERROR + Protocol.SEP + "먼저 로그인해야 합니다");
					continue;
				}

				switch (args[0]) {
				case Protocol.LOGIN:
					if (login(msg) == false) { // 로그인 실패면 연결을 정리하고 스레드 종료
						logout();
						return;
					}
					break;
				case Protocol.LOGOUT:
					logout();
					return; // 스레드 종료

				// ---------- 로비·방·대기실 (임동욱 추가) ----------
				case Protocol.ROOM_LIST_REQ:
					WriteOne(server.getRoomManager().getRoomListMessage());
					break;
				case Protocol.ROOM_CREATE:
					// 방 이름에 | 가 있어도 잘리지 않게 2칸으로만 나눠서 넘긴다 (LOGIN과 같은 이유)
					server.getRoomManager().createRoom(this, lastArg(msg));
					break;
				case Protocol.ROOM_JOIN:
					server.getRoomManager().joinRoom(this, lastArg(msg));
					break;
				case Protocol.ROOM_LEAVE:
					server.getRoomManager().leaveRoom(this);
					break;
				case Protocol.TRAITOR_MODE:
				case Protocol.GAME_START:
					roomCommand(args[0], lastArg(msg));
					break;

				// ---------- 게임 진행: Room을 거쳐 GameEngine으로 넘긴다 (임동욱 추가) ----------
				case Protocol.PLAY:
				case Protocol.DOUBT:
				case Protocol.USE_ITEM:
				case Protocol.ACCUSE:
					Room myRoom = room;
					if (myRoom == null)
						WriteOne(Protocol.ERROR + Protocol.SEP + "방에 들어가 있지 않습니다");
					else
						myRoom.gameAction(this, args);
					break;

				// ---------- 채팅·이모티콘: 같은 방에만 보낸다 (임동욱 추가) ----------
				case Protocol.CHAT:
				case Protocol.EMOJI:
					Room chatRoom = room;
					if (chatRoom == null)
						WriteOne(Protocol.ERROR + Protocol.SEP + "방에 들어가 있지 않습니다");
					else
						chatRoom.chat(this, args[0], lastArg(msg)); // 채팅 안의 | 가 잘리지 않게 나머지를 통째로 넘긴다
					break;

				default:
					server.AppendText("아직 처리하지 않는 명령어: " + args[0]);
					break;
				}
			} catch (IOException e) {
				// 클라이언트 창이 닫히거나 네트워크가 끊기면 readUTF에서 예외가 난다
				server.AppendText(who() + " 연결 끊김");
				logout();
				return;
			} catch (RuntimeException e) {
				// 잘못된 메시지 하나 때문에 이 스레드가 끝나면 이 사람의 요청을 더는 받지 못한다.
				// 언체크 예외는 잡지 않으면 스레드가 강제 종료되므로(강의자료 18) 여기서 잡고 다음 메시지를 기다린다 (임동욱 추가)
				server.AppendText(who() + " 메시지 처리 중 오류: " + e);
			}
		}
	}

	// LOGIN|닉네임 처리. 로그인에 실패해서 연결을 끊어야 하면 false를 돌려준다.
	private boolean login(String msg) {
		if (userName != null) { // 이미 로그인한 사람이 또 보낸 경우: 무시하고 연결은 유지
			WriteOne(Protocol.ERROR + Protocol.SEP + "이미 로그인했습니다");
			return true;
		}
		// 2칸으로만 나눈다. 닉네임에 | 가 들어 있어도 잘리지 않고 통째로 받아서 검사하기 위해서다.
		String[] args = msg.split(Protocol.SEP_REGEX, 2);
		String name = "";
		if (args.length == 2)
			name = args[1].trim();

		// 검사와 목록 추가는 서버의 synchronized 메서드에서 한 번에 한다
		String reason = server.addUser(this, name);
		if (reason == null) {
			WriteOne(Protocol.LOGIN_OK + Protocol.SEP + name);
			if (server.isUdpOn()) // 음성채팅용 번호는 본인에게만 (임동욱 추가)
				WriteOne(Protocol.UDP_KEY + Protocol.SEP + udpKey);
			return true;
		}
		WriteOne(Protocol.LOGIN_FAIL + Protocol.SEP + reason);
		return false;
	}

	// "명령어|나머지" 에서 나머지 부분 (없으면 빈 문자열) - 임동욱 추가
	private String lastArg(String msg) {
		String[] two = msg.split(Protocol.SEP_REGEX, 2);
		if (two.length == 2)
			return two[1];
		return "";
	}

	// 대기실 명령어(TRAITOR_MODE, GAME_START) 처리 - 임동욱 추가
	private void roomCommand(String cmd, String arg) {
		Room myRoom = room;
		if (myRoom == null) {
			WriteOne(Protocol.ERROR + Protocol.SEP + "방에 들어가 있지 않습니다");
			return;
		}
		String reason;
		if (cmd.equals(Protocol.TRAITOR_MODE)) {
			reason = myRoom.setTraitorMode(this, arg);
		} else {
			reason = myRoom.startGame(this);
			if (reason == null) // 시작했으면 로비 목록의 방 상태(WAIT→PLAY)도 바뀐다
				server.getRoomManager().sendListToLobby();
		}
		if (reason != null)
			WriteOne(Protocol.ERROR + Protocol.SEP + reason);
	}

	// 이 클라이언트 한 명에게 전송
	// 여러 스레드(내 스레드, 다른 사람의 WriteAll 등)가 동시에 부를 수 있어서 synchronized로 한 번에 하나씩만 보낸다
	public synchronized void WriteOne(String msg) {
		try {
			dos.writeUTF(msg);
			server.AppendText("[보냄] " + who() + " : " + msg);
		} catch (IOException e) {
			server.AppendText(who() + " 에게 전송 실패");
			// 여기서는 소켓만 닫는다. 그러면 이 사용자의 run()에서 readUTF가 예외를 내고 logout()을 부른다.
			try {
				socket.close();
			} catch (IOException e1) {
				// 이미 닫혀 있으면 더 할 일이 없다
			}
		}
	}

	// 접속자 목록에서 빼고 스트림과 소켓을 닫는다
	public void logout() {
		server.removeUser(this); // 로그인 전이라 목록에 없으면 아무 일도 하지 않는다
		// 접속자 목록에서 먼저 빼야 방을 나갈 때 보내는 방 목록(ROOM_LIST)이 끊긴 사람에게 가지 않는다 (임동욱 수정)
		server.getRoomManager().leaveRoom(this); // 방에 있었으면 나가게 한다 (임동욱 추가)
		// 하나를 닫다가 예외가 나도 나머지는 닫히도록 소켓을 따로 닫는다 (임동욱 수정)
		try {
			dos.close();
			dis.close();
		} catch (IOException e) {
			// 상대가 이미 끊은 경우 등. 아래에서 소켓은 닫는다
		}
		try {
			socket.close(); // 소켓을 닫으면 남은 스트림도 같이 닫힌다
		} catch (IOException e) {
			// 이미 닫혀 있으면 더 할 일이 없다
		}
	}
}
