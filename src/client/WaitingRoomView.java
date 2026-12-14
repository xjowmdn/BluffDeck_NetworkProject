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
import javax.swing.border.EmptyBorder;

import common.Protocol;

// 대기실 화면
// 방에 들어온 사람 목록을 보여 주고, 방장은 배신자 모드를 정하고 게임을 시작한다.
// 버튼을 켜고 끄는 것은 화면 편의일 뿐이고, 방장인지·인원이 되는지는 서버가 다시 검사한다.
public class WaitingRoomView extends JFrame {

	private static final long serialVersionUID = 1L;
	private JPanel contentPane;
	private DefaultListModel<String> userModel = new DefaultListModel<String>();
	private JCheckBox chkTraitor;
	private JButton btnStart;
	private JButton btnLeave;
	private JLabel lblStatus;
	private ChatPanel chatPanel;
	private String[] userNames = new String[0]; // 참가자 목록 (ROOM_INFO)
	private String hostName = "";
	private Vector<String> talkers = new Vector<String>(); // 지금 말하는 사람 (F15)

	private NetworkClient network;
	private LobbyView lobby; // 나가기를 누르면 돌아갈 화면
	private String userName;

	public WaitingRoomView(NetworkClient network, LobbyView lobby, String userName, String roomNo, String roomName) {
		this.network = network;
		this.lobby = lobby;
		this.userName = userName;

		setTitle("Bluff Deck - 대기실 (" + userName + ")");
		setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
		setBounds(100, 100, 960, 540);
		setResizable(false);
		contentPane = new Res.ImagePanel(Res.BACKGROUND); // 나무 벽 배경 그림
		contentPane.setBorder(new EmptyBorder(5, 5, 5, 5));
		setContentPane(contentPane);
		contentPane.setLayout(null);

		JLabel lblTitle = new JLabel(roomNo + "번 방 · " + roomName);
		lblTitle.setFont(new Font("Dialog", Font.BOLD, 28));
		lblTitle.setBounds(40, 20, 600, 40);
		contentPane.add(lblTitle);

		JLabel lblUsers = new JLabel("참가자 (최대 4명, 들어온 순서 = 턴 순서)");
		lblUsers.setBounds(40, 70, 400, 20);
		contentPane.add(lblUsers);

		JList<String> userList = new JList<String>(userModel);
		userList.setCellRenderer(new Res.RowRenderer()); // 줄마다 아이콘이 있는 칸 모양
		JScrollPane scrollPane = new JScrollPane(userList);
		scrollPane.setBounds(40, 95, 400, 200);
		contentPane.add(scrollPane);

		chkTraitor = new JCheckBox("배신자 모드 (3명 이상일 때 적용)");
		chkTraitor.setBounds(480, 95, 400, 30);
		chkTraitor.setEnabled(false); // 방장인지 알기 전에는 꺼 둔다
		contentPane.add(chkTraitor);

		btnStart = new JButton("게임 시작");
		btnStart.setBounds(480, 140, 200, 40);
		btnStart.setEnabled(false);
		contentPane.add(btnStart);

		btnLeave = new JButton("방 나가기");
		btnLeave.setBounds(700, 140, 200, 40);
		contentPane.add(btnLeave);

		chatPanel = new ChatPanel(network, 420, 230);
		chatPanel.setLocation(480, 195);
		contentPane.add(chatPanel);

		lblStatus = new JLabel(" ");
		lblStatus.setBounds(40, 430, 880, 30);
		contentPane.add(lblStatus);
		JCheckBox chkSound = Res.makeSoundCheck(); // 효과음 켜기·끄기
		chkSound.setBounds(853, 26, 61, 26); // 체크박스 3개를 오른쪽 판 끝에 맞춰 같은 간격으로 둔다
		contentPane.add(chkSound);
		JCheckBox chkVoice = Res.makeVoiceCheck(); // 음성 듣기
		chkVoice.setBounds(757, 26, 78, 26);
		contentPane.add(chkVoice);
		JCheckBox chkBgm = Res.makeBgmCheck(); // 배경음악
		chkBgm.setBounds(666, 26, 73, 26);
		contentPane.add(chkBgm);
		Sound.playBgm("room"); // 화면마다 다른 배경음악
		Res.decorate(contentPane); // 글꼴과 색을 도트 그림에 맞춘다
		Res.addBoard(contentPane, 26, 62, 428, 246); // 참가자 목록 뒤의 판
		// 덱 구성 안내: 작은 카드 그림과 장수 (rules.md 1장)
		String[] codes = { Protocol.GOLD, Protocol.SILVER, Protocol.BRONZE, Protocol.WILD };
		String[] counts = { "금화 6", "은화 6", "동화 6", "와일드 2" };
		JLabel lblDeck = new JLabel("덱 20장 · 손패 5장 · 한 번에 1~3장");
		lblDeck.setFont(Res.FONT_BOLD);
		lblDeck.setForeground(Res.GOLD);
		lblDeck.setBounds(40, 330, 400, 20);
		contentPane.add(lblDeck);
		for (int i = 0; i < codes.length; i++) {
			JLabel lblCard = new JLabel(counts[i], Res.mini(codes[i]), JLabel.LEFT);
			lblCard.setFont(Res.FONT_BOLD);
			lblCard.setForeground(Res.CREAM);
			lblCard.setBounds(40 + i * 104, 356, 100, 44);
			contentPane.add(lblCard);
		}
		Res.addBoard(contentPane, 466, 84, 448, 350); // 설정·채팅 뒤의 판
		Res.addBoard(contentPane, 26, 318, 428, 92); // 덱 구성 뒤의 판

		Myaction action = new Myaction();
		chkTraitor.addActionListener(action);
		btnStart.addActionListener(action);
		btnLeave.addActionListener(action);

		addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosing(WindowEvent e) {
				WaitingRoomView.this.network.logout();
			}
		});
		chatPanel.addTalkKey(this); // T·F1 키로 말하기. 부품을 다 붙인 뒤에 부른다
	}

	class Myaction implements ActionListener {
		@Override
		public void actionPerformed(ActionEvent e) {
			if (e.getSource() == chkTraitor) {
				String mode = Protocol.OFF;
				if (chkTraitor.isSelected())
					mode = Protocol.ON;
				network.send(Protocol.TRAITOR_MODE + Protocol.SEP + mode);
			} else if (e.getSource() == btnStart) {
				network.send(Protocol.GAME_START);
			} else if (e.getSource() == btnLeave) {
				leaveRoom();
			}
		}
	}

	// 방 나가기. 결과 화면의 나가기 버튼도 부를 수 있게 따로 뺐다 (송민근 수정)
	public void leaveRoom() {
		// 서버에 알리고 로비로 돌아간다. 서버가 로비 사람들에게 새 방 목록을 보내 준다.
		network.send(Protocol.ROOM_LEAVE);
		network.setWaitingRoomView(null);
		lobby.setLocation(getLocation());
		lobby.showStatus("방에서 나왔습니다");
		lobby.setVisible(true);
		Res.fadeIn(lobby);
		Sound.playBgm("lobby");
		dispose();
	}

	// 참가자 목록을 다시 쓴다 (목록이 바뀌었을 때, 말하는 사람이 바뀌었을 때)
	private void drawUsers() {
		userModel.clear();
		for (int i = 0; i < userNames.length; i++) {
			String line = (i + 1) + ". " + userNames[i];
			if (userNames[i].equals(hostName))
				line += "  (방장)";
			if (userNames[i].equals(userName))
				line += "  ← 나";
			if (talkers.contains(userNames[i]))
				line += "  [말하는 중]";
			userModel.addElement(line);
		}
	}

	// 말하는 사람 표시 (F15)
	public void showTalk(String name, boolean on) {
		talkers.remove(name); // 두 번 들어가지 않게 먼저 뺀다
		if (on)
			talkers.add(name);
		drawUsers();
	}

	// ROOM_INFO|방장|배신자모드|닉1,닉2,...
	public void setInfo(String host, String mode, String names) {
		String[] list = names.split(Protocol.LIST_SEP);
		userNames = list;
		hostName = host;
		drawUsers();

		boolean isHost = host.equals(userName);
		// setSelected는 ActionListener를 부르지 않으므로 서버로 다시 보내지 않는다
		chkTraitor.setSelected(mode.equals(Protocol.ON));
		chkTraitor.setEnabled(isHost);
		btnStart.setEnabled(isHost && list.length >= 2);

		if (isHost && list.length < 2)
			showStatus("2명 이상이 모이면 게임을 시작할 수 있습니다");
		else if (isHost)
			showStatus("게임 시작 버튼을 누르면 게임이 시작됩니다");
		else
			showStatus("방장(" + host + ")이 게임을 시작할 때까지 기다려 주세요");
	}

	// GAME_STARTED|닉1,닉2,... : 게임 화면을 연다 (송민근 수정)
	public void gameStarted(String names) {
		GameView gameView = new GameView(network, this, userName, names);
		gameView.setLocation(getLocation()); // 같은 자리에 뜨게 한다
		network.setGameView(gameView); // 다음 메시지(ROUND_START)부터 게임 화면이 받는다
		gameView.setVisible(true);
		Res.fadeIn(gameView);
		setVisible(false); // 게임이 끝나면 다시 보여 준다
		Sound.playBgm("game"); // (임동욱 추가)
	}

	public ChatPanel getChatPanel() {
		return chatPanel;
	}

	public void showStatus(String msg) {
		lblStatus.setText(msg);
	}
}
