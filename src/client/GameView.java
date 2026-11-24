package client;

import java.awt.Color;
import java.awt.Font;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.Vector;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;

import common.Protocol;

// 게임 화면
// 서버가 보낸 결과를 보여 주고, 카드 내기·의심·아이템 사용 요청을 보낸다. 판정은 모두 서버가 한다.
// NetworkClient가 Swing 스레드에서 receive()를 부르므로 여기서 화면을 바로 바꿔도 된다.
public class GameView extends JFrame {

	private static final long serialVersionUID = 1L;

	private static final int HAND_SIZE = 5; // 손패 칸 수 (rules.md 1장)

	// 색과 글꼴 (공용 클래스가 정해지기 전까지 여기에 둔다)
	private static final Color COLOR_TABLE = new Color(214, 232, 214); // 테이블 배경
	private static final Color COLOR_BOX = new Color(245, 240, 228); // 플레이어 칸 배경
	private static final Color COLOR_MY_BOX = new Color(222, 232, 246); // 내 칸 배경
	private static final Color COLOR_LINE = new Color(150, 140, 120); // 테두리
	private static final Font FONT_TITLE = new Font("Dialog", Font.BOLD, 18);
	private static final Font FONT_BOLD = new Font("Dialog", Font.BOLD, 13);
	private static final Font FONT_NORMAL = new Font("Dialog", Font.PLAIN, 12);

	private JPanel contentPane;
	private Vector<PlayerBox> boxes = new Vector<PlayerBox>(); // 처음 턴 순서대로 (나 포함)

	// 테이블
	private JLabel lblRound;
	private JLabel lblTableCard;
	private JLabel lblPile; // 뒷면 카드 더미
	private JLabel lblReveal; // 뒤집힌 카드와 판정
	private JLabel lblTimer;
	private JLabel lblDirection;

	private JLabel lblNotice; // 안내 문구

	// 내 손패와 버튼
	private JButton[] btnCards = new JButton[HAND_SIZE];
	private JLabel lblPeek; // 엿본 카드 (상태 줄과 따로 두어 ERROR가 와도 지워지지 않는다)
	private JButton btnPlay;
	private JButton btnDoubt;
	private JLabel lblItem;
	private JButton btnItem;

	private DefaultListModel<String> recordModel = new DefaultListModel<String>(); // 라운드 기록
	private JLabel lblStatus; // ERROR 사유

	private NetworkClient network;
	private WaitingRoomView waiting; // 게임이 끝나면 돌아갈 화면
	private String userName;

	// names: GAME_STARTED의 "닉1,닉2,..." (처음 방향의 턴 순서)
	public GameView(NetworkClient network, WaitingRoomView waiting, String userName, String names) {
		this.network = network;
		this.waiting = waiting;
		this.userName = userName;

		setTitle("Bluff Deck - 게임 (" + userName + ")");
		setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
		setBounds(100, 100, 960, 540);
		setResizable(false);
		contentPane = new JPanel();
		contentPane.setBorder(new EmptyBorder(5, 5, 5, 5));
		setContentPane(contentPane);
		contentPane.setLayout(null);

		makePlayers(names.split(Protocol.LIST_SEP));
		makeTable();
		makeHand();
		makeSide();

		// X 버튼으로 창을 닫으면 서버에 LOGOUT을 보낸다 (게임 중이면 서버가 탈락 처리)
		addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosing(WindowEvent e) {
				GameView.this.network.logout();
			}
		});
	}

	// ---------- 화면 만들기 ----------

	// 플레이어 칸. 자리는 여기서 한 번만 정하고 역회전이 나와도 옮기지 않는다
	private void makePlayers(String[] names) {
		int n = names.length;
		int myIdx = 0;
		for (int i = 0; i < n; i++) {
			PlayerBox box = new PlayerBox(names[i]);
			boxes.add(box);
			contentPane.add(box);
			if (names[i].equals(userName))
				myIdx = i;
		}
		boxes.get(myIdx).setBounds(10, 310, 150, 145);

		// 다른 사람은 내 다음 사람부터 왼쪽에서 오른쪽으로. 사람 수가 적으면 가운데로 모은다
		int startX = 10 + (3 - (n - 1)) * 225 / 2;
		for (int i = 1; i < n; i++) {
			int idx = (myIdx + i) % n;
			boxes.get(idx).setBounds(startX + (i - 1) * 225, 10, 220, 95);
		}
	}

	// 가운데 테이블과 안내 문구
	private void makeTable() {
		JPanel table = new JPanel();
		table.setLayout(null);
		table.setBackground(COLOR_TABLE);
		table.setBorder(BorderFactory.createLineBorder(COLOR_LINE));
		table.setBounds(10, 112, 670, 165);
		contentPane.add(table);

		lblRound = new JLabel("라운드 -");
		lblRound.setFont(FONT_BOLD);
		lblRound.setBounds(15, 15, 130, 25);
		table.add(lblRound);

		JLabel lblTableTitle = new JLabel("테이블 카드");
		lblTableTitle.setFont(FONT_NORMAL);
		lblTableTitle.setBounds(15, 55, 130, 20);
		table.add(lblTableTitle);

		lblTableCard = new JLabel("-");
		lblTableCard.setFont(FONT_TITLE);
		lblTableCard.setBounds(15, 78, 130, 30);
		table.add(lblTableCard);

		lblPile = new JLabel("낸 카드 없음");
		lblPile.setFont(FONT_BOLD);
		lblPile.setHorizontalAlignment(SwingConstants.CENTER);
		lblPile.setBounds(155, 15, 360, 65);
		table.add(lblPile);

		lblReveal = new JLabel(" ");
		lblReveal.setFont(FONT_BOLD);
		lblReveal.setHorizontalAlignment(SwingConstants.CENTER);
		lblReveal.setBounds(155, 85, 360, 65);
		table.add(lblReveal);

		lblTimer = new JLabel("-");
		lblTimer.setFont(new Font("Dialog", Font.BOLD, 32));
		lblTimer.setHorizontalAlignment(SwingConstants.CENTER);
		lblTimer.setBounds(530, 20, 125, 50);
		table.add(lblTimer);

		lblDirection = new JLabel("턴 방향 →");
		lblDirection.setFont(FONT_BOLD);
		lblDirection.setHorizontalAlignment(SwingConstants.CENTER);
		lblDirection.setBounds(530, 100, 125, 30);
		table.add(lblDirection);

		lblNotice = new JLabel("게임이 시작되었습니다");
		lblNotice.setFont(FONT_BOLD);
		lblNotice.setHorizontalAlignment(SwingConstants.CENTER);
		lblNotice.setBounds(10, 282, 670, 24);
		contentPane.add(lblNotice);
	}

	// 내 손패, 엿본 카드, 버튼, 상태 줄
	private void makeHand() {
		for (int i = 0; i < HAND_SIZE; i++) {
			btnCards[i] = new JButton("");
			btnCards[i].setFont(FONT_BOLD);
			btnCards[i].setBounds(170 + i * 78, 310, 72, 105);
			btnCards[i].setEnabled(false);
			contentPane.add(btnCards[i]);
		}

		lblPeek = new JLabel(" ");
		lblPeek.setFont(FONT_BOLD);
		lblPeek.setBounds(170, 420, 384, 34);
		contentPane.add(lblPeek);

		btnPlay = new JButton("카드 내기");
		btnPlay.setBounds(566, 310, 114, 34);
		btnPlay.setEnabled(false); // 내 턴이 되기 전에는 꺼 둔다
		contentPane.add(btnPlay);

		btnDoubt = new JButton("의심하기");
		btnDoubt.setBounds(566, 348, 114, 34);
		btnDoubt.setEnabled(false);
		contentPane.add(btnDoubt);

		lblItem = new JLabel("아이템: 없음");
		lblItem.setFont(FONT_BOLD);
		lblItem.setBounds(566, 390, 114, 24);
		contentPane.add(lblItem);

		btnItem = new JButton("아이템 사용");
		btnItem.setBounds(566, 418, 114, 34);
		btnItem.setEnabled(false);
		contentPane.add(btnItem);

		lblStatus = new JLabel(" ");
		lblStatus.setBounds(10, 460, 670, 28);
		contentPane.add(lblStatus);
	}

	// 오른쪽: 라운드 기록, 배신자 자리, 채팅 자리
	private void makeSide() {
		JLabel lblRecord = new JLabel("라운드 기록");
		lblRecord.setFont(FONT_BOLD);
		lblRecord.setBounds(695, 10, 235, 20);
		contentPane.add(lblRecord);

		JList<String> recordList = new JList<String>(recordModel);
		recordList.setFont(FONT_NORMAL);
		JScrollPane scrollPane = new JScrollPane(recordList);
		scrollPane.setBounds(695, 32, 235, 225);
		contentPane.add(scrollPane);

		// 배신자 모드(역할, 고발)와 채팅은 임동욱 담당. 자리만 비워 둔다
		JPanel traitorPanel = new JPanel();
		traitorPanel.setLayout(null);
		traitorPanel.setBorder(BorderFactory.createTitledBorder("배신자"));
		traitorPanel.setBounds(695, 265, 235, 40);
		contentPane.add(traitorPanel);

		JPanel chatPanel = new JPanel();
		chatPanel.setLayout(null);
		chatPanel.setBorder(BorderFactory.createTitledBorder("채팅"));
		chatPanel.setBounds(695, 310, 235, 178);
		contentPane.add(chatPanel);
	}

	// 플레이어 한 명의 칸
	class PlayerBox extends JPanel {
		private static final long serialVersionUID = 1L;
		String name;
		JLabel lblHand; // 남은 카드 수
		JLabel lblPull; // 룰렛을 당긴 횟수
		JLabel lblState; // 생존, 안전, 탈락, 끊김

		PlayerBox(String name) {
			this.name = name;
			setLayout(null);
			setBackground(COLOR_BOX);
			if (name.equals(userName)) // 내 칸은 색으로 구분한다
				setBackground(COLOR_MY_BOX);
			setBorder(BorderFactory.createLineBorder(COLOR_LINE));

			JLabel lblName = new JLabel(name);
			lblName.setFont(FONT_BOLD);
			lblName.setBounds(8, 5, 140, 22);
			add(lblName);

			lblHand = new JLabel("남은 카드 -");
			lblHand.setFont(FONT_NORMAL);
			lblHand.setBounds(8, 28, 135, 20);
			add(lblHand);

			lblPull = new JLabel("룰렛 0회");
			lblPull.setFont(FONT_NORMAL);
			lblPull.setBounds(8, 48, 135, 20);
			add(lblPull);

			lblState = new JLabel("생존");
			lblState.setFont(FONT_BOLD);
			lblState.setBounds(8, 69, 135, 20);
			add(lblState);
		}
	}

	// ---------- 서버 메시지 처리 ----------

	// 게임 메시지를 명령어에 따라 나눈다 (NetworkClient가 Swing 스레드에서 부름)
	public void receive(String[] args) {
		switch (args[0]) {
		case Protocol.ROUND_START: // ROUND_START|라운드번호|테이블카드
			if (args.length >= 3)
				roundStart(args[1], args[2]);
			break;
		default:
			break;
		}
	}

	private void roundStart(String roundNo, String tableCard) {
		lblRound.setText("라운드 " + roundNo);
		lblTableCard.setText(cardName(tableCard));
		lblNotice.setText("라운드 " + roundNo + " 시작");
	}

	// ERROR 사유를 상태 줄에 표시
	public void showError(String reason) {
		lblStatus.setText(reason);
	}

	// 카드 코드를 화면에 보일 이름으로 바꾼다 (rules.md 1장)
	private String cardName(String code) {
		switch (code) {
		case Protocol.GOLD:
			return "금화";
		case Protocol.SILVER:
			return "은화";
		case Protocol.BRONZE:
			return "동화";
		case Protocol.WILD:
			return "와일드";
		}
		return code;
	}
}
