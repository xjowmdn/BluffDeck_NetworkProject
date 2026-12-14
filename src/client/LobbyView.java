package client;

import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.Vector;

import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.border.EmptyBorder;

import common.Protocol;

// 로비 화면
// 방 목록을 보여 주고, 방을 만들거나 골라서 들어간다.
// 서버가 보내는 ROOM_LIST, ROOM_JOIN_OK, ROOM_JOIN_FAIL은 NetworkClient가 받아서 이 화면의 메서드를 부른다.
public class LobbyView extends JFrame {

	private static final long serialVersionUID = 1L;
	private JPanel contentPane;
	private DefaultListModel<String> listModel = new DefaultListModel<String>(); // 화면에 보이는 방 목록 글자
	private Vector<String> roomNos = new Vector<String>(); // 목록 줄마다의 방 번호 (같은 순서)
	private JList<String> roomList;
	private JTextField txtRoomName;
	private JButton btnCreate;
	private JButton btnJoin;
	private JButton btnRefresh;
	private JLabel lblStatus;

	private NetworkClient network;
	private String userName;

	public LobbyView(NetworkClient network, String userName) {
		this.network = network;
		this.userName = userName;

		setTitle("Bluff Deck - 로비 (" + userName + ")");
		setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
		setBounds(100, 100, 960, 540);
		setResizable(false);
		contentPane = new Res.ImagePanel(Res.BACKGROUND); // 나무 벽 배경 그림
		contentPane.setBorder(new EmptyBorder(5, 5, 5, 5));
		setContentPane(contentPane);
		contentPane.setLayout(null);

		JLabel lblTitle = new JLabel("로비");
		lblTitle.setFont(new Font("Dialog", Font.BOLD, 28));
		lblTitle.setBounds(40, 20, 200, 40);
		contentPane.add(lblTitle);

		JLabel lblUser = new JLabel("닉네임: " + userName);
		lblUser.setBounds(680, 30, 170, 30);
		contentPane.add(lblUser);

		JLabel lblList = new JLabel("방 목록 (번호 · 이름 · 인원 · 상태)");
		lblList.setBounds(40, 70, 400, 20);
		contentPane.add(lblList);

		roomList = new JList<String>(listModel);
		roomList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION); // 한 번에 한 방만 고른다
		roomList.setCellRenderer(new Res.RowRenderer()); // 줄마다 아이콘이 있는 칸 모양
		JScrollPane scrollPane = new JScrollPane(roomList);
		scrollPane.setBounds(40, 95, 600, 320);
		contentPane.add(scrollPane);

		JLabel lblRoomName = new JLabel("새 방 이름 (1~" + Protocol.ROOM_NAME_MAX + "자)");
		lblRoomName.setBounds(680, 95, 240, 20);
		contentPane.add(lblRoomName);

		txtRoomName = new JTextField();
		txtRoomName.setBounds(680, 120, 240, 33);
		contentPane.add(txtRoomName);

		btnCreate = new JButton("방 만들기");
		btnCreate.setBounds(680, 160, 240, 40);
		contentPane.add(btnCreate);

		btnJoin = new JButton("선택한 방 입장");
		btnJoin.setBounds(680, 250, 240, 40);
		contentPane.add(btnJoin);

		btnRefresh = new JButton("새로고침");
		btnRefresh.setBounds(680, 300, 240, 40);
		contentPane.add(btnRefresh);

		lblStatus = new JLabel("방을 고르거나 새로 만드세요");
		lblStatus.setBounds(40, 430, 880, 30);
		contentPane.add(lblStatus);
		// 게임 방법 요약 (빈 자리를 채우면서 처음 하는 사람에게 규칙을 알려 준다)
		JLabel lblHelp = new JLabel("<html>카드를 뒷면으로 내고<br>테이블 카드라고 우기세요.<br>들키면 러시안룰렛! 마지막 1명이 승리</html>");
		lblHelp.setBounds(680, 370, 244, 54);
		contentPane.add(lblHelp);
		JCheckBox chkBgm = Res.makeBgmCheck(); // 배경음악 켜기·끄기 (임동욱 추가)
		chkBgm.setBounds(861, 32, 73, 26); // 닉네임과 같은 줄 오른쪽 끝
		contentPane.add(chkBgm);
		Res.decorate(contentPane); // 글꼴과 색을 도트 그림에 맞춘다 (버튼에 소리가 붙으므로 한 번만 부른다)
		lblHelp.setFont(Res.FONT_NORMAL);
		Res.addBoard(contentPane, 26, 62, 628, 368); // 방 목록 뒤의 판
		Res.addBoard(contentPane, 666, 84, 268, 270); // 방 만들기·입장 뒤의 판
		Res.addBoard(contentPane, 666, 362, 268, 68); // 게임 방법 뒤의 판

		Myaction action = new Myaction();
		btnCreate.addActionListener(action);
		txtRoomName.addActionListener(action); // 방 이름 칸에서 Enter = 방 만들기
		btnJoin.addActionListener(action);
		btnRefresh.addActionListener(action);

		// 창을 닫으면 서버에 LOGOUT을 보낸다
		addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosing(WindowEvent e) {
				LobbyView.this.network.logout();
			}
		});
	}

	// 버튼 처리
	class Myaction implements ActionListener {
		@Override
		public void actionPerformed(ActionEvent e) {
			if (e.getSource() == btnCreate || e.getSource() == txtRoomName) {
				// 방 이름 검사는 서버가 한다. 그대로 보낸다.
				network.send(Protocol.ROOM_CREATE + Protocol.SEP + txtRoomName.getText().trim());
			} else if (e.getSource() == btnJoin) {
				int index = roomList.getSelectedIndex();
				if (index < 0) {
					showStatus("입장할 방을 목록에서 고르세요");
					return;
				}
				network.send(Protocol.ROOM_JOIN + Protocol.SEP + roomNos.get(index));
			} else if (e.getSource() == btnRefresh) {
				network.send(Protocol.ROOM_LIST_REQ);
			}
		}
	}

	// ROOM_LIST|1,해적선,2,4,WAIT;2,보물섬,4,4,PLAY  →  rest = "1,해적선,2,4,WAIT;2,보물섬,4,4,PLAY"
	public void setRoomList(String rest) {
		listModel.clear();
		roomNos.clear();
		if (rest.equals(Protocol.EMPTY)) {
			listModel.addElement("(만들어진 방이 없습니다)");
			roomNos.add(Protocol.EMPTY); // 줄 수를 맞추기 위해 넣어 둔다 (이 줄을 골라서 입장하면 서버가 "없는 방"으로 거절)
			return;
		}
		String[] items = rest.split(Protocol.ITEM_SEP); // 방 하나씩
		for (int i = 0; i < items.length; i++) {
			String[] f = items[i].split(Protocol.LIST_SEP); // 번호, 이름, 현재인원, 최대인원, 상태
			if (f.length < 5)
				continue;
			String state = "대기 중";
			if (f[4].equals(Protocol.PLAYING))
				state = "게임 중";
			listModel.addElement(f[0] + "번    " + f[1] + "    (" + f[2] + "/" + f[3] + ")    " + state);
			roomNos.add(f[0]);
		}
	}

	// ROOM_JOIN_OK: 대기실 화면을 열고 로비는 숨긴다
	public void joinOk(String roomNo, String roomName) {
		WaitingRoomView waiting = new WaitingRoomView(network, this, userName, roomNo, roomName);
		waiting.setLocation(getLocation()); // 창이 같은 자리에 뜨도록 (4개 띄워 시연할 때 편하게)
		network.setWaitingRoomView(waiting);
		waiting.setVisible(true);
		Res.fadeIn(waiting);
		setVisible(false);
		txtRoomName.setText("");
	}

	public void showStatus(String msg) {
		lblStatus.setText(msg);
	}
}
