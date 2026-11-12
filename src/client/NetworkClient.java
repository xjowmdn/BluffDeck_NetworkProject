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
	// 내가 일부러 연결을 닫았는지 (LOGOUT, LOGIN_FAIL). 끊김 메시지를 띄울지 판단할 때 사용
	// close()는 화면 스레드에서, 읽기는 수신 스레드에서 하므로 volatile로 바뀐 값이 바로 보이게 한다 (강의자료 07)
	private volatile boolean closed = false;

	public NetworkClient(ClientMain clientMain) {
		this.clientMain = clientMain;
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
		// 2칸으로만 나눈다. LOGIN_FAIL 사유 "닉네임에 | , ; 는 쓸 수 없습니다" 안에 | 가 있어서
		// 그냥 split하면 사유가 "닉네임에 " 까지만 남는다.
		String[] args = msg.split(Protocol.SEP_REGEX, 2);
		String arg = "";
		if (args.length == 2)
			arg = args[1];

		switch (args[0]) {
		case Protocol.LOGIN_OK:
			clientMain.loginOk(arg);
			break;
		case Protocol.LOGIN_FAIL:
			clientMain.loginFail(arg);
			break;
		case Protocol.ERROR:
			clientMain.showStatus(arg);
			break;
		default:
			// 로비·게임 메시지는 다음 단계에서 case를 추가한다
			break;
		}
	}
}
