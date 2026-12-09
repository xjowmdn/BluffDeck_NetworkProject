package server;

import java.awt.EventQueue;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.IOException;
import java.net.DatagramSocket;
import java.net.ServerSocket;
import java.security.SecureRandom;
import java.util.Vector;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;

import common.Protocol;

// 블러프 덱 서버
// 포트 번호를 입력하고 Server Start 버튼을 누르면 서버소켓을 열고 AcceptServer 스레드를 시작한다.
// 로그창(textArea)에는 서버에서 일어나는 일을 출력한다.
// 실행할 때 포트 번호를 주면(java server.BluffServer 30000) 창 없이 바로 시작하고 로그는 콘솔에 출력한다. (송민근 수정)
// 화면이 없는 서버 컴퓨터(EC2)에서는 JFrame을 만드는 순간 HeadlessException이 나므로,
// JFrame을 상속하지 않고 창이 필요할 때만 frame 필드에 만든다. (송민근 수정)
public class BluffServer {

	private JFrame frame = null; // 서버 창. 창 없이 실행하면 null로 남는다 (송민근 수정)
	private JPanel contentPane;
	private JTextArea textArea; // 서버 로그를 출력하는 창
	private JTextField txtPortNumber; // 포트 번호 입력칸
	private JButton btnServerStart; // 서버 시작 버튼

	private ServerSocket serverSocket; // 클라이언트 접속을 기다리는 서버소켓
	private Vector<UserService> userVec = new Vector<UserService>(); // 로그인한 접속자 목록
	private RoomManager roomManager = new RoomManager(this); // 방 목록 관리 (임동욱 추가)
	// UDP 포트를 열지 못했으면 null. 접속자를 받기 전에 정해지고 그 뒤로는 바뀌지 않는다 (임동욱 추가)
	private UdpServer udpServer = null;
	// UDP 번호용. 번호를 알면 남의 이름으로 말할 수 있어서, 다음 값을 짐작하기 어려운 SecureRandom을 쓴다 (임동욱 추가)
	private SecureRandom random = new SecureRandom();

	public static void main(String[] args) {
		// 포트 번호를 주면 창 없이 실행 (배포용, 송민근 수정)
		if (args.length > 0) {
			int port;
			try {
				port = Integer.parseInt(args[0].trim());
			} catch (NumberFormatException e) {
				System.out.println("포트 번호는 숫자로 입력해야 합니다. 예: java server.BluffServer " + Protocol.PORT);
				return; // 서버를 시작하지 않고 끝낸다
			}
			BluffServer server = new BluffServer(false);
			server.startServer(port);
			// 성공하면 AcceptServer 스레드가 계속 돌기 때문에 main이 끝나도 프로그램은 꺼지지 않는다
			return;
		}

		// 포트 번호가 없으면 지금까지처럼 창을 띄운다
		EventQueue.invokeLater(new Runnable() {
			public void run() {
				try {
					BluffServer server = new BluffServer();
					server.frame.setVisible(true);
				} catch (Exception e) {
					e.printStackTrace();
				}
			}
		});
	}

	// 창으로 실행 (인자 없이 실행했을 때)
	public BluffServer() {
		this(true);
	}

	// useWindow가 false면 창 없이 실행한다. 이때는 Swing 부품을 하나도 만들지 않는다 (송민근 수정)
	public BluffServer(boolean useWindow) {
		if (useWindow)
			makeWindow();
	}

	// 서버 창을 만든다 (송민근 수정: 생성자에 있던 내용을 그대로 옮기고 frame에 붙이도록 바꿈)
	private void makeWindow() {
		frame = new JFrame();
		frame.setTitle("Bluff Deck Server");
		frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
		frame.setBounds(100, 100, 400, 450);
		contentPane = new JPanel();
		contentPane.setBorder(new EmptyBorder(5, 5, 5, 5));
		frame.setContentPane(contentPane);
		contentPane.setLayout(null); // 위치를 setBounds로 직접 정한다

		// 로그창: 내용이 많아지면 스크롤되도록 JScrollPane 안에 넣는다
		JScrollPane scrollPane = new JScrollPane();
		scrollPane.setBounds(12, 10, 360, 300);
		contentPane.add(scrollPane);

		textArea = new JTextArea();
		textArea.setEditable(false); // 로그는 읽기만 한다
		scrollPane.setViewportView(textArea);

		JLabel lblPortNumber = new JLabel("Port Number");
		lblPortNumber.setBounds(12, 322, 90, 26);
		contentPane.add(lblPortNumber);

		txtPortNumber = new JTextField();
		txtPortNumber.setHorizontalAlignment(SwingConstants.CENTER);
		txtPortNumber.setText(String.valueOf(Protocol.PORT)); // 기본값 30000
		txtPortNumber.setBounds(110, 322, 262, 26);
		contentPane.add(txtPortNumber);
		txtPortNumber.setColumns(10);

		btnServerStart = new JButton("Server Start");
		btnServerStart.setBounds(12, 360, 360, 35);
		contentPane.add(btnServerStart);
		btnServerStart.addActionListener(new StartAction());
	}

	// Server Start 버튼을 눌렀을 때 실행되는 내부 클래스
	class StartAction implements ActionListener {
		@Override
		public void actionPerformed(ActionEvent e) {
			int port;
			try {
				port = Integer.parseInt(txtPortNumber.getText().trim());
			} catch (NumberFormatException e1) {
				AppendText("포트 번호는 숫자로 입력해야 합니다.");
				return; // 서버를 시작하지 않고 다시 입력하게 한다
			}
			// 서버 여는 부분은 창 없는 실행과 같이 쓰도록 startServer로 옮김 (송민근 수정)
			if (startServer(port) == false)
				return; // 실패하면 버튼을 그대로 두어 다시 누를 수 있게 한다
			btnServerStart.setText("Server Running..");
			btnServerStart.setEnabled(false); // 서버를 두 번 실행하지 못하게 막는다
			txtPortNumber.setEnabled(false); // 실행 중에는 포트를 바꾸지 못하게 막는다
		}
	}

	// 서버소켓을 열고 UDP와 AcceptServer를 시작한다. 성공하면 true, 실패하면 false
	// 창 있는 실행(StartAction)과 창 없는 실행(main)이 같이 쓴다 (송민근 수정: StartAction 안에 있던 것을 꺼냄)
	public boolean startServer(int port) {
		try {
			serverSocket = new ServerSocket(port); // 이 포트로 접속을 받을 준비
		} catch (IOException e) {
			// 이미 같은 포트로 서버가 켜져 있을 때 등
			AppendText("서버소켓 생성 실패: " + e.getMessage());
			return false;
		} catch (IllegalArgumentException e) {
			// 포트 번호가 0~65535 밖일 때
			AppendText("포트 번호는 0~65535 사이여야 합니다.");
			return false;
		}
		AppendText("Bluff Deck Server Running.. (port " + serverSocket.getLocalPort() + ")");

		startUdp(serverSocket.getLocalPort()); // 접속을 받기 전에 열어야 로그인할 때 번호를 줄 수 있다 (임동욱 추가)

		// accept를 반복할 스레드 시작 (accept는 멈춰서 기다리므로 화면 스레드와 분리해야 한다)
		AcceptServer acceptServer = new AcceptServer(this, serverSocket);
		acceptServer.start();
		return true;
	}

	// TCP와 같은 번호의 UDP 포트를 열고 UdpServer 스레드를 시작한다 (F15, 임동욱 추가)
	void startUdp(int port) {
		try {
			udpServer = new UdpServer(this, new DatagramSocket(port));
			udpServer.start();
			AppendText("UDP 음성채팅 준비 (port " + port + ")");
		} catch (IOException e) {
			AppendText("UDP 소켓 생성 실패: " + e.getMessage() + " (음성채팅 없이 진행)"); // 게임은 TCP만으로 할 수 있다
		}
	}

	public boolean isUdpOn() {
		return udpServer != null;
	}

	// UDP 번호로 로그인한 사람을 찾는다. 없으면 null (UdpServer에서 부름, 임동욱 추가)
	public synchronized UserService findUser(int key) {
		for (int i = 0; i < userVec.size(); i++) {
			if (userVec.get(i).getUdpKey() == key)
				return userVec.get(i);
		}
		return null;
	}

	// 닉네임을 검사하고, 통과하면 접속자 목록에 넣는다.
	// 통과하면 null, 실패하면 화면에 띄울 사유를 돌려준다.
	// synchronized: 두 사람이 같은 닉네임으로 동시에 들어와도 한 명만 통과하게 하기 위해서
	public synchronized String addUser(UserService user, String name) {
		if (name.length() == 0)
			return "닉네임을 입력하세요";
		// 게임 화면 자리에 이름이 들어갈 칸이 좁아서 길이를 제한한다
		if (name.length() > Protocol.NAME_MAX)
			return "닉네임은 " + Protocol.NAME_MAX + "자 이하로 입력하세요";
		// 이 문자들은 메시지 구분자로 쓰여서 닉네임에 들어가면 메시지가 깨진다 (protocol.md 0.2)
		if (name.contains(Protocol.SEP) || name.contains(Protocol.LIST_SEP) || name.contains(Protocol.ITEM_SEP))
			return "닉네임에 | , ; 는 쓸 수 없습니다";
		// "-"는 빈 값 표시라서 닉네임이 "-"이면 GAME_OVER|동욱|LAST|- 같은 메시지에서 구분할 수 없다
		if (name.equals(Protocol.EMPTY))
			return "닉네임으로 - 는 쓸 수 없습니다";
		for (int i = 0; i < userVec.size(); i++) {
			if (userVec.get(i).getUserName().equals(name))
				return "이미 사용 중인 닉네임입니다";
		}
		// 다른 사람과 겹치지 않는 UDP 번호를 정한다 (임동욱 추가)
		int key = random.nextInt();
		while (findUser(key) != null)
			key = random.nextInt();
		user.setUdpKey(key);
		user.setUserName(name);
		userVec.add(user);
		AppendText(name + " 로그인. 현재 접속자 수 " + userVec.size());
		return null;
	}

	// 접속자 목록에서 뺀다 (끊김, LOGOUT, 로그인 실패 때 UserService.logout()에서 부름)
	public synchronized void removeUser(UserService user) {
		if (userVec.remove(user)) // 목록에 있었을 때만 true
			AppendText(user.getUserName() + " 퇴장. 현재 접속자 수 " + userVec.size());
	}

	// 로그인한 모든 접속자에게 전송
	// synchronized: 보내는 도중에 다른 스레드가 목록에 넣거나 빼서 순서가 꼬이지 않게 하기 위해서
	public synchronized void WriteAll(String msg) {
		for (int i = 0; i < userVec.size(); i++) {
			UserService user = userVec.get(i);
			user.WriteOne(msg);
		}
	}

	// 방에 들어가 있지 않은(로비에 있는) 접속자에게만 전송 (S→로비, 방 목록 갱신용) - 임동욱 추가
	public synchronized void WriteLobby(String msg) {
		for (int i = 0; i < userVec.size(); i++) {
			UserService user = userVec.get(i);
			if (user.getRoom() == null)
				user.WriteOne(msg);
		}
	}

	public RoomManager getRoomManager() {
		return roomManager;
	}

	// 로그창에 한 줄 출력
	// AcceptServer 같은 다른 스레드에서도 부르므로, 화면 변경은 invokeLater로 Swing 스레드에 맡긴다
	public void AppendText(String str) {
		// 창 없이 실행하면 로그창이 없으므로 콘솔에 출력한다 (송민근 수정)
		if (frame == null) {
			System.out.println(str);
			return;
		}
		SwingUtilities.invokeLater(new Runnable() {
			public void run() {
				textArea.append(str + "\n");
				textArea.setCaretPosition(textArea.getText().length()); // 커서를 맨 아래로 옮겨 자동 스크롤
			}
		});
	}
}
