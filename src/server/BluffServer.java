package server;

import java.awt.EventQueue;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.IOException;
import java.net.ServerSocket;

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

// 블러프 덱 서버 화면
// 포트 번호를 입력하고 Server Start 버튼을 누르면 서버소켓을 열고 AcceptServer 스레드를 시작한다.
// 로그창(textArea)에는 서버에서 일어나는 일을 출력한다.
public class BluffServer extends JFrame {

	private static final long serialVersionUID = 1L;
	private JPanel contentPane;
	private JTextArea textArea; // 서버 로그를 출력하는 창
	private JTextField txtPortNumber; // 포트 번호 입력칸
	private JButton btnServerStart; // 서버 시작 버튼

	private ServerSocket serverSocket; // 클라이언트 접속을 기다리는 서버소켓

	public static void main(String[] args) {
		EventQueue.invokeLater(new Runnable() {
			public void run() {
				try {
					BluffServer frame = new BluffServer();
					frame.setVisible(true);
				} catch (Exception e) {
					e.printStackTrace();
				}
			}
		});
	}

	public BluffServer() {
		setTitle("Bluff Deck Server");
		setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
		setBounds(100, 100, 400, 450);
		contentPane = new JPanel();
		contentPane.setBorder(new EmptyBorder(5, 5, 5, 5));
		setContentPane(contentPane);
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
			try {
				int port = Integer.parseInt(txtPortNumber.getText().trim());
				serverSocket = new ServerSocket(port); // 이 포트로 접속을 받을 준비
			} catch (NumberFormatException e1) {
				AppendText("포트 번호는 숫자로 입력해야 합니다.");
				return; // 서버를 시작하지 않고 다시 입력하게 한다
			} catch (IOException e1) {
				// 이미 같은 포트로 서버가 켜져 있을 때 등
				AppendText("서버소켓 생성 실패: " + e1.getMessage());
				return;
			}
			AppendText("Bluff Deck Server Running.. (port " + serverSocket.getLocalPort() + ")");
			btnServerStart.setText("Server Running..");
			btnServerStart.setEnabled(false); // 서버를 두 번 실행하지 못하게 막는다
			txtPortNumber.setEnabled(false); // 실행 중에는 포트를 바꾸지 못하게 막는다

			// accept를 반복할 스레드 시작 (accept는 멈춰서 기다리므로 화면 스레드와 분리해야 한다)
			AcceptServer acceptServer = new AcceptServer(BluffServer.this, serverSocket);
			acceptServer.start();
		}
	}

	// 로그창에 한 줄 출력
	// AcceptServer 같은 다른 스레드에서도 부르므로, 화면 변경은 invokeLater로 Swing 스레드에 맡긴다
	public void AppendText(String str) {
		SwingUtilities.invokeLater(new Runnable() {
			public void run() {
				textArea.append(str + "\n");
				textArea.setCaretPosition(textArea.getText().length()); // 커서를 맨 아래로 옮겨 자동 스크롤
			}
		});
	}
}
