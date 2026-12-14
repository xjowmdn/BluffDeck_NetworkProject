package client;

import java.awt.EventQueue;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;

import common.Protocol;

// 접속 화면 (클라이언트 시작)
// 닉네임, 서버 IP, 포트를 입력하고 접속 버튼을 누르면 서버에 연결해서 LOGIN을 보낸다.
// 결과(LOGIN_OK / LOGIN_FAIL)는 NetworkClient의 수신 스레드가 받아서 loginOk / loginFail을 부른다.
public class ClientMain extends JFrame {

	private static final long serialVersionUID = 1L;
	private JPanel contentPane;
	private JTextField txtUserName;
	private JTextField txtIpAddress;
	private JTextField txtPortNumber;
	private JButton btnConnect;
	private JLabel lblStatus; // 접속 중, 실패 사유 등을 보여 주는 줄

	private NetworkClient network; // 서버 연결 (접속 버튼을 누를 때 만든다)

	public static void main(String[] args) {
		// 도트 글꼴이 번지지 않게 글자 경계를 흐리게 하는 처리를 끈다
		System.setProperty("awt.useSystemAAFontSettings", "off");
		System.setProperty("swing.aatext", "false");
		EventQueue.invokeLater(new Runnable() {
			public void run() {
				try {
					ClientMain frame = new ClientMain();
					frame.setVisible(true);
				} catch (Exception e) {
					e.printStackTrace();
				}
			}
		});
	}

	public ClientMain() {
		setTitle("Bluff Deck");
		setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
		// 모든 화면을 960x540으로 고정한다 (한 화면에 4개를 띄워 시연, 계획서 4.3)
		setBounds(100, 100, 960, 540);
		setResizable(false);
		contentPane = new Res.ImagePanel(Res.BACKGROUND); // 나무 벽 배경 그림
		contentPane.setBorder(new EmptyBorder(5, 5, 5, 5));
		setContentPane(contentPane);
		contentPane.setLayout(null);

		JLabel lblTitle = new JLabel(Res.LOGO); // 제목은 도트 글자 그림
		lblTitle.setHorizontalAlignment(SwingConstants.CENTER);
		lblTitle.setBounds(230, 60, 500, 70);
		contentPane.add(lblTitle);

		JLabel lblSub = new JLabel("해적선 거짓말 카드 대결");
		lblSub.setHorizontalAlignment(SwingConstants.CENTER);
		lblSub.setBounds(230, 130, 500, 25);
		contentPane.add(lblSub);

		JLabel lblUserName = new JLabel("닉네임");
		lblUserName.setBounds(330, 190, 90, 33);
		contentPane.add(lblUserName);

		txtUserName = new JTextField();
		txtUserName.setHorizontalAlignment(SwingConstants.CENTER);
		txtUserName.setBounds(420, 190, 210, 33);
		contentPane.add(txtUserName);

		JLabel lblIpAddress = new JLabel("서버 IP");
		lblIpAddress.setBounds(330, 235, 90, 33);
		contentPane.add(lblIpAddress);

		txtIpAddress = new JTextField("127.0.0.1"); // 한 PC에서 테스트할 때의 기본값
		txtIpAddress.setHorizontalAlignment(SwingConstants.CENTER);
		txtIpAddress.setBounds(420, 235, 210, 33);
		contentPane.add(txtIpAddress);

		JLabel lblPortNumber = new JLabel("포트");
		lblPortNumber.setBounds(330, 280, 90, 33);
		contentPane.add(lblPortNumber);

		txtPortNumber = new JTextField(String.valueOf(Protocol.PORT)); // 기본값 30000
		txtPortNumber.setHorizontalAlignment(SwingConstants.CENTER);
		txtPortNumber.setBounds(420, 280, 210, 33);
		contentPane.add(txtPortNumber);

		btnConnect = new JButton("접속");
		btnConnect.setBounds(330, 335, 300, 40);
		contentPane.add(btnConnect);

		lblStatus = new JLabel("닉네임은 1~" + Protocol.NAME_MAX + "자, | , ; 와 - 한 글자는 쓸 수 없습니다");
		lblStatus.setHorizontalAlignment(SwingConstants.CENTER);
		lblStatus.setBounds(180, 390, 600, 30);
		contentPane.add(lblStatus);
		JCheckBox chkBgm = Res.makeBgmCheck(); // 배경음악 켜기·끄기 (모든 화면이 체크 상태를 같이 쓴다)
		chkBgm.setBounds(861, 26, 73, 26); // 로비와 같은 자리
		contentPane.add(chkBgm);
		Res.decorate(contentPane); // 글꼴과 색을 도트 그림에 맞춘다
		Sound.playBgm("title"); // 화면마다 다른 배경음악 (Sound 참고)
		Res.addBoard(contentPane, 300, 178, 360, 210); // 입력칸 뒤의 판

		// 버튼을 누르거나 입력칸에서 Enter를 쳐도 접속하도록 같은 리스너를 붙인다
		Myaction action = new Myaction();
		btnConnect.addActionListener(action);
		txtUserName.addActionListener(action);
		txtIpAddress.addActionListener(action);
		txtPortNumber.addActionListener(action);

		// 창을 닫을 때 서버에 LOGOUT을 보내서 서버가 바로 접속자 목록에서 빼게 한다
		addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosing(WindowEvent e) {
				if (network != null)
					network.logout();
			}
		});
	}

	// 접속 버튼 / Enter 처리
	class Myaction implements ActionListener {
		@Override
		public void actionPerformed(ActionEvent e) {
			if (btnConnect.isEnabled() == false) // 이미 접속 중이면 Enter를 또 쳐도 무시
				return;

			String userName = txtUserName.getText().trim();
			String ip = txtIpAddress.getText().trim();
			int port;
			try {
				port = Integer.parseInt(txtPortNumber.getText().trim());
			} catch (NumberFormatException e1) {
				showStatus("포트 번호는 숫자로 입력하세요");
				return;
			}
			// 포트 번호는 1~65535만 가능하다. 범위 밖이면 InetSocketAddress가 IllegalArgumentException을 내는데,
			// 이건 IOException이 아니라서 아래 catch에 걸리지 않고 버튼이 꺼진 채로 남는다.
			if (port < 1 || port > 65535) {
				showStatus("포트 번호는 1~65535 사이로 입력하세요");
				return;
			}
			// 닉네임 검사는 서버가 한다 (판정은 서버가 한다는 원칙). 여기서는 그대로 보낸다.

			btnConnect.setEnabled(false); // 결과가 올 때까지 다시 누르지 못하게 막는다
			showStatus("접속 중...");
			network = new NetworkClient(ClientMain.this);
			// 연결은 최대 3초 걸릴 수 있어서 화면 스레드에서 하면 그동안 창이 멈춘다. 별도 스레드에서 한다.
			ConnectThread ct = new ConnectThread(network, ip, port, userName);
			ct.start();
		}
	}

	// 서버 연결을 맡는 스레드. 끝나면 결과를 invokeLater로 화면 스레드에 알린다.
	class ConnectThread extends Thread {
		private NetworkClient net;
		private String ip;
		private int port;
		private String userName;

		ConnectThread(NetworkClient net, String ip, int port, String userName) {
			this.net = net;
			this.ip = ip;
			this.port = port;
			this.userName = userName;
		}

		public void run() {
			try {
				net.connect(ip, port);
			} catch (IOException e1) {
				// 서버가 꺼져 있거나 IP·포트가 틀렸을 때. 화면은 Swing 스레드에서 바꾼다.
				SwingUtilities.invokeLater(new Runnable() {
					public void run() {
						showStatus("서버에 연결할 수 없습니다. IP와 포트, 서버 실행 여부를 확인하세요.");
						btnConnect.setEnabled(true);
					}
				});
				return;
			}
			net.send(Protocol.LOGIN + Protocol.SEP + userName);
		}
	}

	// LOGIN_OK를 받았을 때 (NetworkClient가 Swing 스레드에서 부름): 로비 화면을 열고 이 창은 숨긴다
	public void loginOk(String userName) {
		LobbyView lobby = new LobbyView(network, userName);
		lobby.setLocation(getLocation()); // 같은 자리에 뜨게 한다
		network.setLobbyView(lobby);
		lobby.setVisible(true);
		Res.fadeIn(lobby);
		setVisible(false);
		Sound.playBgm("lobby"); // 화면마다 다른 배경음악
		network.send(Protocol.ROOM_LIST_REQ); // 로비에 들어가면 방 목록부터 받는다 (protocol.md 1장)
	}

	// LOGIN_FAIL을 받았을 때. 연결은 NetworkClient가 이미 닫았다.
	public void loginFail(String reason) {
		showStatus(reason);
		btnConnect.setEnabled(true); // 닉네임을 고쳐서 다시 접속할 수 있게 한다
		txtUserName.requestFocus();
	}

	// 접속 후에 서버와 연결이 끊겼을 때
	public void connectionLost() {
		setVisible(true); // 로비·대기실에 있었으면 이 창이 숨겨져 있으므로 다시 보여 준다
		Sound.playBgm("title");
		Res.fadeIn(this);
		showStatus("서버와 연결이 끊겼습니다. 다시 접속하세요.");
		btnConnect.setEnabled(true);
		txtUserName.setEnabled(true);
		txtIpAddress.setEnabled(true);
		txtPortNumber.setEnabled(true);
	}

	// 상태 줄에 문장 표시 (ERROR 메시지도 여기에 띄운다)
	public void showStatus(String msg) {
		lblStatus.setText(msg);
	}
}
