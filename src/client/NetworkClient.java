package client;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;

import javax.swing.SwingUtilities;

import common.Protocol;

// 서버와의 연결을 맡는 클래스
// 소켓을 열고, 메시지를 보내고(send), 받는 스레드(ListenNetwork)에서 받은 메시지를 알맞은 화면에 넘겨준다.
// 화면마다 소켓을 따로 만들지 않고 이 객체 하나를 계속 넘겨서 쓴다.
public class NetworkClient {

	private Socket socket;
	private DataInputStream dis;
	private DataOutputStream dos;
	private ClientMain clientMain; // 접속 화면 (LOGIN 결과를 알려 줄 곳)
	private LobbyView lobbyView = null; // 로그인 후에 생긴다
	private WaitingRoomView waitingRoomView = null; // 방에 들어가 있을 때만 있다
	private GameView gameView = null; // 게임 중일 때만 있다 (송민근 추가)
	// 내가 일부러 연결을 닫았는지 (LOGOUT, LOGIN_FAIL). 끊김 메시지를 띄울지 판단할 때 사용
	// close()는 화면 스레드에서, 읽기는 수신 스레드에서 하므로 volatile로 바뀐 값이 바로 보이게 한다 (강의자료 07)
	private volatile boolean closed = false;

	public NetworkClient(ClientMain clientMain) {
		this.clientMain = clientMain;
	}

	// 화면이 바뀔 때 받은 메시지를 넘겨줄 화면을 알려 준다
	public void setLobbyView(LobbyView lobbyView) {
		this.lobbyView = lobbyView;
	}

	public void setWaitingRoomView(WaitingRoomView waitingRoomView) {
		this.waitingRoomView = waitingRoomView;
	}

	// 송민근 추가
	public void setGameView(GameView gameView) {
		this.gameView = gameView;
	}

	// 창을 닫을 때: 서버에 LOGOUT을 보내고 연결을 닫는다
	public void logout() {
		send(Protocol.LOGOUT);
		close();
	}

	// 서버에 연결하고 수신 스레드를 시작한다. 연결에 실패하면 IOException이 그대로 밖으로 나간다.
	public void connect(String ip, int port) throws IOException {
		socket = new Socket();
		// new Socket(ip, port)로 바로 연결하면 IP를 잘못 입력했을 때 20초 넘게 화면이 멈춘다.
		// 그래서 빈 소켓을 만든 뒤 3초까지만 기다리도록 connect에 시간을 준다.
		socket.connect(new InetSocketAddress(ip, port), 3000);
		dis = new DataInputStream(socket.getInputStream());
		dos = new DataOutputStream(socket.getOutputStream());

		ListenNetwork net = new ListenNetwork();
		net.start();
	}

	// 서버로 메시지 한 개 전송
	// 화면 스레드와 나중에 생길 다른 스레드가 동시에 보낼 수 있어서 synchronized로 한 번에 하나씩만 보낸다
	public synchronized void send(String msg) {
		if (dos == null) // 연결에 실패해서 스트림이 없으면 보낼 수 없다 (실패 후 창을 닫을 때 등)
			return;
		try {
			dos.writeUTF(msg);
		} catch (IOException e) {
			// 보내기 실패는 "내가 일부러 닫은 것"이 아니므로 close()를 쓰지 않고 소켓만 닫는다.
			// 그러면 수신 스레드의 readUTF가 예외를 내고, closed가 false라서 끊김이 화면에 표시된다.
			try {
				socket.close();
			} catch (IOException e1) {
			}
		}
	}

	// 연결 종료. 여러 번 불려도 문제가 없도록 했다.
	public synchronized void close() {
		closed = true;
		try {
			if (dos != null)
				dos.close();
			if (dis != null)
				dis.close();
			if (socket != null)
				socket.close();
		} catch (IOException e) {
		}
	}

	// 서버 메시지를 받아서 화면에 넘겨주는 스레드
	class ListenNetwork extends Thread {
		public void run() {
			while (true) {
				try {
					String msg = dis.readUTF(); // 메시지가 올 때까지 여기서 기다린다
					System.out.println("[받음] " + msg); // 테스트용 콘솔 출력

					// LOGIN_FAIL을 받으면 서버가 곧 소켓을 닫는다.
					// 그 전에 내가 먼저 closed로 표시해 두어야 아래 catch에서 "연결 끊김"을 잘못 띄우지 않는다.
					String[] args = msg.split(Protocol.SEP_REGEX, 2);
					if (args[0].equals(Protocol.LOGIN_FAIL)) {
						close();
						handleLater(msg);
						break; // 수신 스레드 종료
					}
					handleLater(msg);
				} catch (IOException e) {
					if (closed == false) { // 내가 닫은 게 아니라면 서버 쪽에서 끊긴 것
						close();
						SwingUtilities.invokeLater(new Runnable() {
							public void run() {
								closeViews(); // 로비·대기실 창을 닫고 접속 화면으로 돌아간다
								clientMain.connectionLost();
							}
						});
					}
					break;
				}
			}
		}
	}

	// 수신 스레드에서 화면을 직접 바꾸면 안 되므로 Swing 스레드(EDT)에 맡긴다 (계획서 5.3)
	private void handleLater(final String msg) {
		SwingUtilities.invokeLater(new Runnable() {
			public void run() {
				handle(msg);
			}
		});
	}

	// 명령어를 보고 알맞은 화면의 메서드를 부른다 (Swing 스레드에서 실행됨)
	private void handle(String msg) {
		String[] args = msg.split(Protocol.SEP_REGEX); // 칸마다 나눈 것 (ROOM_INFO처럼 칸이 여러 개인 메시지용)
		// 사유처럼 문장이 들어가는 마지막 칸은 2칸으로만 나눠서 쓴다.
		// LOGIN_FAIL 사유 "닉네임에 | , ; 는 쓸 수 없습니다" 안에 | 가 있어서 그냥 split하면 사유가 잘린다.
		String[] two = msg.split(Protocol.SEP_REGEX, 2);
		String rest = "";
		if (two.length == 2)
			rest = two[1];

		switch (args[0]) {
		case Protocol.LOGIN_OK:
			clientMain.loginOk(rest);
			break;
		case Protocol.LOGIN_FAIL:
			clientMain.loginFail(rest);
			break;
		case Protocol.ERROR:
			showError(rest);
			break;

		// ---------- 로비 ----------
		case Protocol.ROOM_LIST: // ROOM_LIST|방1;방2;...
			if (lobbyView != null)
				lobbyView.setRoomList(rest);
			break;
		case Protocol.ROOM_JOIN_OK: // ROOM_JOIN_OK|방번호|방이름
			if (lobbyView != null && args.length >= 3)
				lobbyView.joinOk(args[1], args[2]);
			break;
		case Protocol.ROOM_JOIN_FAIL: // ROOM_JOIN_FAIL|사유
			if (lobbyView != null)
				lobbyView.showStatus(rest);
			break;

		// ---------- 대기실 ----------
		case Protocol.ROOM_INFO: // ROOM_INFO|방장|배신자모드|닉1,닉2,...
			if (waitingRoomView != null && args.length >= 4)
				waitingRoomView.setInfo(args[1], args[2], args[3]);
			break;
		case Protocol.GAME_STARTED: // GAME_STARTED|닉1,닉2,...
			if (gameView != null) { // 지난 게임의 결과를 보던 중에 새 게임이 시작된 경우
				gameView.dispose();
				gameView = null;
			}
			if (waitingRoomView != null)
				waitingRoomView.gameStarted(rest);
			break;

		// ---------- 게임: GameView가 명령어를 보고 나눠서 처리한다 (송민근 추가) ----------
		case Protocol.ROUND_START:
		case Protocol.HAND:
		case Protocol.PLAYED:
		case Protocol.REVEAL:
		case Protocol.TURN:
		case Protocol.TIMER:
		case Protocol.TIMEOUT:
		case Protocol.SAFE:
		case Protocol.FORCE_CHECK:
		case Protocol.ROUND_END:
		case Protocol.ROULETTE:
		case Protocol.PLAYER_OUT:
		case Protocol.GAME_OVER:
		case Protocol.ITEM:
		case Protocol.ITEM_USED:
		case Protocol.PEEK_RESULT:
		case Protocol.ROLE: // 배신자 모드 (임동욱 추가)
		case Protocol.ACCUSE_RESULT:
			if (gameView != null)
				gameView.receive(args);
			break;

		// ---------- 채팅·이모티콘: 대기실과 게임 화면 양쪽에 쓴다 ----------
		// 게임 중에는 대기실 창이 숨겨져 있을 뿐이라, 같이 써 두면 대기실로 돌아갔을 때도 대화가 이어진다
		case Protocol.CHAT_MSG: // CHAT_MSG|닉네임|내용
			String[] chat = msg.split(Protocol.SEP_REGEX, 3); // 내용에 | 가 있어도 잘리지 않게 3칸으로만 나눈다
			if (chat.length < 3)
				break;
			Sound.play("chat");
			if (waitingRoomView != null)
				waitingRoomView.getChatPanel().addChat(chat[1], chat[2]);
			if (gameView != null)
				gameView.getChatPanel().addChat(chat[1], chat[2]);
			break;
		case Protocol.EMOJI_MSG: // EMOJI_MSG|닉네임|번호
			if (args.length < 3)
				break;
			Sound.play("pop");
			if (waitingRoomView != null)
				waitingRoomView.getChatPanel().addEmoji(args[1], args[2]);
			if (gameView != null) {
				gameView.getChatPanel().addEmoji(args[1], args[2]);
				gameView.showEmoji(args[1], args[2]); // 보낸 사람 자리에도 띄운다
			}
			break;
		default:
			break;
		}
	}

	// ERROR는 지금 보고 있는 화면의 상태 줄에 띄운다
	private void showError(String reason) {
		if (gameView != null)
			gameView.showError(reason);
		else if (waitingRoomView != null)
			waitingRoomView.showStatus(reason);
		else if (lobbyView != null)
			lobbyView.showStatus(reason);
		else
			clientMain.showStatus(reason);
	}

	// 연결이 끊겼을 때 로비·대기실·게임 창을 닫는다
	private void closeViews() {
		if (gameView != null)
			gameView.dispose();
		if (waitingRoomView != null)
			waitingRoomView.dispose();
		if (lobbyView != null)
			lobbyView.dispose();
		gameView = null;
		waitingRoomView = null;
		lobbyView = null;
	}
}
