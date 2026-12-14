package client;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.Random;
import java.util.Vector;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JCheckBox;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;

import common.Protocol;

// 게임 화면
// 서버가 보낸 결과를 보여 주고, 카드 내기·의심·아이템 사용 요청을 보낸다. 판정은 모두 서버가 한다.
// NetworkClient가 Swing 스레드에서 receive()를 부르므로 여기서 화면을 바로 바꿔도 된다.
public class GameView extends JFrame {

	private static final long serialVersionUID = 1L;

	private static final int HAND_SIZE = 5; // 손패 칸 수 (rules.md 1장)
	private static final int HURRY_SECONDS = 5; // 남은 시간이 이 이하면 빨간색으로 보여 준다
	private static final String[] ITEM_KINDS = { Protocol.PEEK, Protocol.REVERSE, Protocol.RELOAD };
	private static final int MAX_PLAY = 3; // 한 번에 낼 수 있는 최대 장수 (rules.md 2.2)

	// 색과 글꼴: 공용 클래스 Res의 팔레트와 도트 글꼴을 쓴다 (임동욱 수정)
	private static final Color COLOR_BOX = Res.PAPER; // 플레이어 칸 배경 (카드와 같은 종이색)
	private static final Color COLOR_MY_BOX = new Color(250, 228, 160); // 내 칸 배경
	private static final Color COLOR_LINE = Res.INK; // 테두리
	private static final Color COLOR_TURN = Res.GOLD; // 지금 차례인 사람의 테두리
	private static final Color COLOR_SAFE = Res.GREEN; // 안전
	private static final Color COLOR_DEAD = Res.RED; // 룰렛 탈락
	private static final Color COLOR_LEFT = new Color(120, 112, 100); // 연결 끊김
	private static final Color COLOR_OUT_BOX = Res.PAPER_DARK; // 빠진 사람의 칸 배경
	private static final Color COLOR_TEXT = Res.CREAM; // 테이블·나무 위 글자
	private static final Color COLOR_GOLD = new Color(255, 221, 110);
	private static final Color COLOR_SILVER = new Color(214, 220, 228);
	private static final Color COLOR_BRONZE = new Color(224, 170, 120);
	private static final Color COLOR_WILD = new Color(206, 178, 236);
	private static final Font FONT_TITLE = Res.FONT_TITLE;
	private static final Font FONT_BOLD = Res.FONT_BOLD;
	private static final Font FONT_NORMAL = Res.FONT_NORMAL;
	private static final int CARD_Y = 316; // 손패 카드의 위치. 고른 카드는 PICK_UP만큼 위로 올린다 (임동욱 추가)
	private static final int PICK_UP = 12;
	private static final int HOVER_UP = 4; // 마우스를 올린 카드는 조금만 올린다
	private static final int EMOJI_MS = 2500; // 이모티콘을 자리에 보여 주는 시간
	private static final int FLIP_MS = 35; // 카드 뒤집기 한 장면의 시간
	private static final int[] FLIP_W = { 30, 22, 14, 6, 2 }; // 뒤집을 때 카드 폭 (뒷면은 이 순서, 앞면은 거꾸로)
	// 룰렛 연출. 서버가 ROULETTE 3초 뒤 PLAYER_OUT과 다음 TURN을 보내므로 전체가 3초 안에 끝나야 한다
	// 뒤집기 기다림 0.5초 + 돌리기 1.5초 + 결과 0.8초 = 약 2.8초
	private static final int ROULETTE_FRAMES = 12; // 실린더 그림 수 (Res.roulette(0~11))
	// 한 칸씩 넘기는 간격. 점점 느려진다 (24칸 = 두 바퀴, 합 1.5초). 칸 수는 12의 배수여야 마지막 장면이 멈출 칸이 된다
	private static final int[] SPIN_MS = { 25, 25, 25, 30, 30, 30, 35, 35, 40, 40, 45, 50,
			55, 60, 65, 70, 75, 80, 90, 100, 100, 115, 130, 150 };
	private static final int REVEAL_WAIT_MS = 500; // 판정 직후면 카드 뒤집기가 먼저 보이도록 기다리는 시간
	private static final int ROULETTE_SHOW_MS = 800; // 멈춘 뒤 결과를 보여 주는 시간
	private static final int BOARD_MIN_W = 160; // 룰렛 판의 최소 폭
	// 손 움직임 칸 (F16). 상대 칸 오른쪽 가운데에 손패 수만큼 작은 칸을 둔다
	private static final int HOVER_W = 10;
	private static final int HOVER_H = 14;
	private static final int HOVER_GAP = 3;
	private static final Color COLOR_HOVER_OFF = Res.WOOD_LIGHT; // 평소 칸
	private static final Color COLOR_HOVER_ON = Res.GOLD; // 상대가 마우스를 올린 칸

	private JPanel contentPane;
	private Vector<PlayerBox> boxes = new Vector<PlayerBox>(); // 처음 턴 순서대로 (나 포함)

	// 테이블
	private JPanel table;
	private JLabel lblRound;
	private JLabel lblTableCard;
	private JLabel lblPile; // 누가 몇 장 냈는지, 더미가 몇 장인지
	private JLabel[] lblBacks = new JLabel[MAX_PLAY]; // 방금 낸 카드 (뒷면)
	private JLabel lblReveal; // 마지막 판정. 다음 판정이나 새 라운드까지 남겨 둔다
	private JLabel[] lblFronts = new JLabel[MAX_PLAY]; // 마지막 판정에서 뒤집힌 카드
	private JLabel lblRoulette; // 마지막 룰렛: 누가 당겼는지. 다음 룰렛까지 남겨 둔다
	private JLabel lblRouletteResult; // 마지막 룰렛: 결과와 당긴 횟수
	private JPanel rouletteBoard; // 룰렛 연출 판. 연출하는 동안만 테이블 가운데에 띄운다
	private JLabel lblBoardTitle; // 판 위 글자: "이름 룰렛 n회째"
	private JLabel lblCylinder; // 실린더 그림
	private JLabel lblBoardResult; // 판 아래 글자: 결과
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

	private ResultView resultView; // 게임 결과. 게임이 끝나면 테이블과 손패 자리에 보여 준다

	private DefaultListModel<String> recordModel = new DefaultListModel<String>(); // 라운드 기록
	private JList<String> recordList;
	private JLabel lblStatus; // ERROR 사유
	private TraitorPanel traitorPanel; // 배신자 모드 칸 (임동욱 추가)
	private ChatPanel chatPanel; // 채팅 칸 (임동욱 추가)

	private NetworkClient network;
	private WaitingRoomView waiting; // 게임이 끝나면 돌아갈 화면
	private String userName;

	// 서버가 알려 준 현재 상태 (화면 표시용. 판정은 서버가 한다)
	private Vector<String> hand = new Vector<String>(); // 내 손패. 버튼과 같은 순서
	private boolean[] picked = new boolean[HAND_SIZE]; // 같은 카드가 여러 장일 수 있어서 카드 이름이 아니라 위치로 고른다
	private int pileCount = 0; // 더미에 쌓인 장수
	private String lastPlayer = ""; // 직전에 카드를 낸 사람
	private boolean timedOut = false; // 이번에 낸 카드가 시간 초과로 대신 낸 것인지
	private boolean forward = true; // 턴 방향. 새 게임마다 GameView를 새로 만들므로 처음 방향에서 시작한다
	private Vector<PlayerBox> outBoxes = new Vector<PlayerBox>(); // PLAYER_OUT이 온 순서. 순위를 매길 때 거꾸로 쓴다
	private boolean gameOver = false; // 게임이 끝나 결과를 보는 중인지 (X 버튼의 동작이 달라진다)
	private boolean watching = false; // 탈락해서 관전 중인지
	private String turnNo = "0"; // 요청에 붙여 보낼 턴 번호
	private String requestTurnNo = ""; // 마지막으로 요청을 보낸 턴 번호. 그 턴이 아직 이어지는지 확인할 때 쓴다
	private String turnNotice = ""; // 이번 턴의 안내 문구. 아이템 사용 안내 뒤에 이어서 보여 준다
	private String myItem = ""; // 이번 라운드에 받은 아이템 코드. 없으면 ""
	private boolean itemUsed = false; // 이번 라운드에 내 아이템을 썼는지
	private boolean myTurn = false;
	private boolean canDoubt = false;
	private int revealCount = 0; // 판정 횟수. 뒤집기 중에 새 판정이 오면 이전 애니메이션을 멈추는 데 쓴다 (임동욱 추가)
	private long lastRevealTime = 0; // 마지막 판정(REVEAL)을 받은 시각. 룰렛 연출을 뒤집기 뒤에 시작하려고 둔다
	private int rouletteCount = 0; // 룰렛 연출 번호. 바뀌면 진행 중인 연출이 그만 그린다 (revealCount와 같은 방식)
	// 아직 화면에 반영하지 않은 룰렛 결과. 연출이 취소되면 이 값으로 바로 반영한다
	private boolean rouletteDone = true;
	private String pendName = "";
	private String pendResult = "";
	private String pendCount = "";
	private Random random = new Random(); // 실린더가 멈출 칸 (화면 연출용)
	private int hoverIndex = Protocol.HOVER_NONE; // 내가 지금 마우스를 올린 손패 칸 (F16)

	// names: GAME_STARTED의 "닉1,닉2,..." (처음 방향의 턴 순서)
	public GameView(NetworkClient network, WaitingRoomView waiting, String userName, String names) {
		this.network = network;
		this.waiting = waiting;
		this.userName = userName;

		setTitle("Bluff Deck - 게임 (" + userName + ")");
		setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
		setBounds(100, 100, 960, 540);
		setResizable(false);
		contentPane = new Res.ImagePanel(Res.BACKGROUND); // 나무 벽 배경 그림 (임동욱 수정)
		contentPane.setBorder(new EmptyBorder(5, 5, 5, 5));
		setContentPane(contentPane);
		contentPane.setLayout(null);

		makePlayers(names.split(Protocol.LIST_SEP));
		makeTable();
		makeHand();
		makeSide();
		// 도트 글꼴·색 적용과 뒤에 까는 판 (임동욱 추가). 플레이어 칸은 decorate가 바꾸지 않는다
		Res.decorate(contentPane);

		resultView = new ResultView(this); // GAME_OVER를 받을 때까지 숨겨 둔다
		resultView.setBounds(10, 112, 670, 343);
		resultView.setVisible(false);
		contentPane.add(resultView);
		// 판은 다른 부품을 다 붙인 뒤에 붙여야 맨 뒤에 그려진다 (임동욱 추가)
		Res.addBoard(contentPane, 4, 280, 682, 212); // 손패·버튼 뒤
		Res.addBoard(contentPane, 684, 2, 254, 492); // 기록·배신자·채팅 뒤

		// 게임 중에 X 버튼으로 창을 닫으면 서버에 LOGOUT을 보낸다 (서버가 탈락 처리)
		// 게임이 끝난 뒤에는 대기실로 버튼과 똑같이 대기실로 돌아간다
		addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosing(WindowEvent e) {
				if (gameOver)
					backToRoom();
				else
					GameView.this.network.logout();
			}
		});
		chatPanel.addTalkKey(this); // T·F1 키로 말하기. 부품을 다 붙인 뒤에 부른다 (임동욱 추가)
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
			boxes.get(idx).makeHoverCells(); // 상대 칸에만 손 움직임 칸을 둔다. 크기가 정해진 뒤에 만든다
		}
	}

	// 가운데 테이블과 안내 문구
	private void makeTable() {
		table = new Res.ImagePanel(Res.TABLE); // 나무 테두리와 펠트 그림 (임동욱 수정)
		table.setLayout(null);
		table.setBounds(10, 112, 670, 166);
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
		lblTableCard.setBounds(15, 74, 150, 36);
		table.add(lblTableCard);

		lblPile = new JLabel("낸 카드 없음");
		lblPile.setFont(FONT_BOLD);
		lblPile.setHorizontalAlignment(SwingConstants.CENTER);
		lblPile.setBounds(155, 8, 360, 24);
		table.add(lblPile);

		lblReveal = new JLabel(" ");
		lblReveal.setFont(FONT_BOLD);
		lblReveal.setHorizontalAlignment(SwingConstants.CENTER);
		lblReveal.setBounds(155, 84, 360, 24);
		table.add(lblReveal);

		lblRoulette = new JLabel(" ");
		lblRoulette.setFont(FONT_BOLD);
		lblRoulette.setBounds(15, 114, 225, 20);
		table.add(lblRoulette);

		lblRouletteResult = new JLabel(" ");
		lblRouletteResult.setFont(FONT_BOLD);
		lblRouletteResult.setBounds(15, 136, 225, 20);
		table.add(lblRouletteResult);

		makeRouletteBoard();

		for (int i = 0; i < MAX_PLAY; i++) {
			lblBacks[i] = makeCardLabel(287 + i * 34, 36);
			lblBacks[i].setIcon(Res.MINI_BACK); // 낸 카드는 뒷면 그림 (임동욱 수정)
			table.add(lblBacks[i]);
			lblFronts[i] = makeCardLabel(287 + i * 34, 112);
			table.add(lblFronts[i]);
		}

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

	// 룰렛 연출 판. 테이블 가운데에 두고 ROULETTE를 받았을 때만 보여 준다
	private void makeRouletteBoard() {
		// 위 글자가 잘리지 않게 가장 긴 "이름 룰렛 6회째"를 실제 글꼴로 재서 폭을 정한다
		FontMetrics fm = table.getFontMetrics(FONT_BOLD);
		int w = BOARD_MIN_W;
		for (int i = 0; i < boxes.size(); i++) {
			int textW = fm.stringWidth(boxes.get(i).name + " 룰렛 6회째") + 20; // 테두리와 여백 20
			if (textW > w)
				w = textW;
		}
		rouletteBoard = new JPanel();
		rouletteBoard.setLayout(null);
		rouletteBoard.setBackground(Res.WOOD_DARK);
		rouletteBoard.setBorder(BorderFactory.createLineBorder(Res.INK, 2));
		rouletteBoard.setBounds((670 - w) / 2, 8, w, 150); // 테이블(폭 670) 가운데. 폭이 160이면 x는 255

		lblBoardTitle = new JLabel(" ");
		lblBoardTitle.setFont(FONT_BOLD);
		lblBoardTitle.setForeground(Res.CREAM);
		lblBoardTitle.setHorizontalAlignment(SwingConstants.CENTER);
		lblBoardTitle.setBounds(2, 6, w - 4, 20);
		rouletteBoard.add(lblBoardTitle);

		lblCylinder = new JLabel(Res.roulette(0));
		lblCylinder.setBounds((w - 80) / 2, 32, 80, 80);
		rouletteBoard.add(lblCylinder);

		lblBoardResult = new JLabel(" ");
		lblBoardResult.setFont(FONT_BOLD);
		lblBoardResult.setHorizontalAlignment(SwingConstants.CENTER);
		lblBoardResult.setBounds(2, 120, w - 4, 20);
		rouletteBoard.add(lblBoardResult);

		table.add(rouletteBoard);
		table.setComponentZOrder(rouletteBoard, 0); // 다른 부품(낸 카드, 뒤집힌 카드)보다 위에 그린다
		rouletteBoard.setVisible(false);
	}

	// 테이블 위의 작은 카드 한 장(30x42 그림). 보여 줄 때만 setVisible(true) (임동욱 수정)
	private JLabel makeCardLabel(int x, int y) {
		JLabel label = new JLabel("");
		label.setBounds(x, y, 30, 42);
		label.setVisible(false);
		return label;
	}

	// 내 손패, 엿본 카드, 버튼, 상태 줄
	private void makeHand() {
		for (int i = 0; i < HAND_SIZE; i++) {
			btnCards[i] = new JButton("");
			btnCards[i].setBounds(170 + i * 78, CARD_Y, 72, 104); // 카드 그림 크기 (임동욱 수정)
			btnCards[i].setContentAreaFilled(false); // 버튼 모양 없이 그림만 보이게 한다
			btnCards[i].setBorderPainted(false);
			btnCards[i].setFocusPainted(false);
			btnCards[i].setMargin(new Insets(0, 0, 0, 0));
			btnCards[i].addMouseListener(new CardHover(i)); // 마우스를 올리면 살짝 뜬다 (임동욱 추가)
			btnCards[i].setVisible(false); // HAND를 받으면 카드 수만큼 보여 준다
			btnCards[i].addActionListener(new CardAction(i));
			contentPane.add(btnCards[i]);
		}

		lblPeek = new JLabel(" ");
		lblPeek.setFont(FONT_BOLD);
		lblPeek.setBounds(170, 424, 384, 30);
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
		// 32x32 아이템 아이콘이 테두리 안에 들어가도록 다른 버튼보다 높게 만든다 (아래 lblStatus는 460부터)
		btnItem.setBounds(566, 416, 114, 42);
		btnItem.setEnabled(false);
		contentPane.add(btnItem);

		lblStatus = new JLabel(" ");
		lblStatus.setBounds(10, 460, 670, 28);
		contentPane.add(lblStatus);

		Myaction action = new Myaction();
		btnPlay.addActionListener(action);
		btnDoubt.addActionListener(action);
		btnItem.addActionListener(action);
	}

	// 오른쪽: 라운드 기록, 배신자 자리, 채팅 자리
	private void makeSide() {
		JLabel lblRecord = new JLabel("기록"); // 오른쪽에 체크박스 3개를 두려고 짧게 함 (임동욱 수정)
		lblRecord.setFont(FONT_BOLD);
		lblRecord.setBounds(695, 10, 235, 20);
		contentPane.add(lblRecord);

		recordList = new JList<String>(recordModel);
		recordList.setFont(FONT_NORMAL);
		JScrollPane scrollPane = new JScrollPane(recordList);
		scrollPane.setBounds(695, 32, 235, 225);
		contentPane.add(scrollPane);

		JCheckBox chkSound = Res.makeSoundCheck(); // 효과음 켜기·끄기 (임동욱 추가)
		chkSound.setBounds(862, 8, 70, 22);
		contentPane.add(chkSound);
		JCheckBox chkVoice = Res.makeVoiceCheck(); // 음성 듣기 (임동욱 추가)
		chkVoice.setText("음성"); // 칸이 좁아서 짧게 쓴다. 체크 상태는 대기실과 같이 쓴다 (임동욱 추가)
		chkVoice.setToolTipText("음성 듣기");
		chkVoice.setBounds(800, 8, 60, 22);
		contentPane.add(chkVoice);
		JCheckBox chkBgm = Res.makeBgmCheck(); // 배경음악 (임동욱 추가)
		chkBgm.setText("음악");
		chkBgm.setToolTipText("배경음악");
		chkBgm.setBounds(738, 8, 60, 22);
		contentPane.add(chkBgm);

		// 배신자 모드(역할, 고발)와 채팅 (임동욱 추가)
		String[] names = new String[boxes.size()];
		for (int i = 0; i < boxes.size(); i++) {
			names[i] = boxes.get(i).name;
		}
		traitorPanel = new TraitorPanel(this, userName, names);
		traitorPanel.setBounds(695, 262, 235, 48);
		contentPane.add(traitorPanel);

		chatPanel = new ChatPanel(network, 235, 174);
		chatPanel.setLocation(695, 314);
		contentPane.add(chatPanel);
	}

	// 플레이어 한 명의 칸
	class PlayerBox extends JPanel {
		private static final long serialVersionUID = 1L;
		String name;
		JLabel lblHand; // 남은 카드 수
		JLabel lblPull; // 룰렛을 당긴 횟수
		JLabel lblState; // 생존, 안전, 탈락, 연결 끊김
		boolean out = false; // 탈락하거나 나갔는지
		JLabel lblEmoji; // 받은 이모티콘 (임동욱 추가)
		JLabel lblVoice; // 말하는 동안 보이는 마이크 그림 (임동욱 추가)
		JLabel[] lblHovers = null; // 손 움직임 칸 (F16). 내 칸에는 없다
		int emojiCount = 0; // 이모티콘을 받은 횟수. 새 이모티콘이 오면 이전 타이머가 지우지 않게 한다
		String result = "생존"; // 결과 화면에 적을 사유
		// 결과 화면용 기록. 재장전하면 ROULETTE의 당긴횟수가 0부터 다시 세므로 받은 메시지 수를 따로 센다
		int pullTotal = 0;
		int[] itemCounts = new int[ITEM_KINDS.length]; // ITEM_KINDS와 같은 순서

		PlayerBox(String name) {
			this.name = name;
			setLayout(null);
			setBackground(COLOR_BOX);
			if (name.equals(userName)) // 내 칸은 색으로 구분한다
				setBackground(COLOR_MY_BOX);
			setTurn(false); // 테두리 (임동욱 수정: 카드처럼 두 겹)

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

			lblEmoji = new JLabel(); // 이모티콘을 받으면 잠깐 보여 준다 (임동욱 추가)
			lblEmoji.setSize(32, 32);
			lblEmoji.setVisible(false);
			add(lblEmoji);

			lblVoice = new JLabel(Res.VOICE); // (임동욱 추가)
			lblVoice.setSize(24, 24);
			lblVoice.setVisible(false);
			add(lblVoice);
		}

		// 손 움직임 칸 5개를 오른쪽 가운데에 만든다 (F16)
		// 상대 장수와 상관없이 항상 5칸: 장수에 맞추면 칸을 줄이는 순간과 PLAYED가 오는 순간이 어긋나 보인다
		// 오른쪽 끝을 이모티콘(오른쪽 위)과 맞추고, 위아래는 이모티콘과 마이크(오른쪽 아래) 사이에 둔다
		void makeHoverCells() {
			lblHovers = new JLabel[HAND_SIZE];
			int totalW = HAND_SIZE * HOVER_W + (HAND_SIZE - 1) * HOVER_GAP;
			int x = getWidth() - 8 - totalW; // 이모티콘 오른쪽 끝(getWidth() - 40 + 32)과 같은 곳에서 끝난다
			int y = (getHeight() - HOVER_H) / 2;
			for (int i = 0; i < HAND_SIZE; i++) {
				lblHovers[i] = new JLabel();
				lblHovers[i].setOpaque(true); // 배경색이 보이게 한다
				lblHovers[i].setBackground(COLOR_HOVER_OFF);
				lblHovers[i].setBorder(BorderFactory.createLineBorder(COLOR_LINE, 1));
				lblHovers[i].setBounds(x + i * (HOVER_W + HOVER_GAP), y, HOVER_W, HOVER_H);
				add(lblHovers[i]);
			}
		}

		// 상대가 보고 있는 칸만 밝게 한다. HOVER_NONE이면 모두 어둡게
		void showHover(int cell) {
			if (lblHovers == null)
				return;
			for (int i = 0; i < HAND_SIZE; i++) {
				if (i == cell)
					lblHovers[i].setBackground(COLOR_HOVER_ON);
				else
					lblHovers[i].setBackground(COLOR_HOVER_OFF);
			}
		}

		// 말하는 동안 오른쪽 아래에 마이크 그림을 보여 준다 (임동욱 추가)
		void showTalk(boolean on) {
			lblVoice.setLocation(getWidth() - 36, getHeight() - 36);
			lblVoice.setVisible(on);
		}

		// 이모티콘 표시. 오른쪽 위에 띄우고 EMOJI_MS 뒤에 지운다 (임동욱 추가)
		void showEmoji(int no) {
			emojiCount++;
			lblEmoji.setIcon(Res.emoji(no));
			lblEmoji.setLocation(getWidth() - 40, 6);
			lblEmoji.setVisible(true);
			new EmojiTimer(this, emojiCount).start();
		}

		void setState(String text, Color color) {
			lblState.setText(text);
			lblState.setForeground(color);
		}

		// 지금 차례인 사람이면 두꺼운 테두리로 표시한다
		void setTurn(boolean turn) {
			// 바깥은 진한 선, 안쪽은 차례일 때 금색 두꺼운 선, 아니면 종이색 선 (임동욱 수정)
			if (turn)
				setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(COLOR_LINE, 2),
						BorderFactory.createLineBorder(COLOR_TURN, 3)));
			else
				setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(COLOR_LINE, 2),
						BorderFactory.createLineBorder(Res.PAPER_DARK, 2)));
		}
	}

	// ---------- 연출 (임동욱 추가) ----------

	// 이모티콘을 정해진 시간 뒤에 지우는 스레드. 화면은 Swing 스레드에서 바꾼다 (강의자료 07)
	class EmojiTimer extends Thread {
		private PlayerBox box;
		private int count; // 이 타이머가 맡은 이모티콘 번호

		EmojiTimer(PlayerBox box, int count) {
			this.box = box;
			this.count = count;
		}

		public void run() {
			try {
				Thread.sleep(EMOJI_MS);
			} catch (InterruptedException e) {
				return;
			}
			SwingUtilities.invokeLater(new Runnable() {
				public void run() {
					if (box.emojiCount == count) // 그 사이 새 이모티콘이 왔으면 그대로 둔다
						box.lblEmoji.setVisible(false);
				}
			});
		}
	}

	// 판정 때 카드를 뒤집는 스레드: 뒷면 폭을 줄였다가 앞면 폭을 늘린다
	class FlipThread extends Thread {
		private String[] cards;
		private int count; // 시작할 때의 판정 번호
		private boolean lie; // 다 뒤집은 뒤 낼 소리 (거짓/진실)

		FlipThread(String[] cards, int count, boolean lie) {
			this.cards = cards;
			this.count = count;
			this.lie = lie;
		}

		public void run() {
			for (int step = 0; step < FLIP_W.length * 2; step++) {
				final int s = step;
				SwingUtilities.invokeLater(new Runnable() {
					public void run() {
						if (revealCount != count) // 다음 판정이 시작됐으면 그만 그린다
							return;
						for (int i = 0; i < cards.length && i < MAX_PLAY; i++) {
							if (s < FLIP_W.length)
								lblFronts[i].setIcon(Res.narrow(Res.MINI_BACK, FLIP_W[s]));
							else
								lblFronts[i].setIcon(Res.narrow(Res.mini(cards[i]), FLIP_W[FLIP_W.length * 2 - 1 - s]));
						}
					}
				});
				try {
					Thread.sleep(FLIP_MS);
				} catch (InterruptedException e) {
					return;
				}
			}
			SwingUtilities.invokeLater(new Runnable() {
				public void run() {
					if (revealCount != count)
						return;
					for (int i = 0; i < cards.length && i < MAX_PLAY; i++) {
						lblFronts[i].setIcon(Res.mini(cards[i])); // 마지막은 원래 크기 그림
					}
					if (lie)
						Sound.play("lie");
					else
						Sound.play("truth");
				}
			});
		}
	}

	// 손패 카드에 마우스를 올리면 살짝 띄운다. 고른 카드는 이미 올라가 있으므로 그대로 둔다
	// 룰렛 연출 스레드: 실린더 그림을 점점 느리게 넘기다가 멈추고 결과를 보여 준 뒤 판을 숨긴다
	// 멈추는 칸은 화면 연출일 뿐이고 실제 실탄 위치와 관계없다 (실탄 위치는 서버만 안다)
	class RouletteThread extends Thread {
		private String name;
		private String result;
		private String count;
		private int no; // 시작할 때의 rouletteCount

		RouletteThread(String name, String result, String count, int no) {
			this.name = name;
			this.result = result;
			this.count = count;
			this.no = no;
		}

		public void run() {
			// 판정 직후면 카드 뒤집기가 먼저 보이게 남은 시간만큼 기다린다. 고발 실패처럼 판정이 없었으면 바로 시작
			long passed = System.currentTimeMillis() - lastRevealTime;
			if (passed < REVEAL_WAIT_MS) {
				try {
					Thread.sleep(REVEAL_WAIT_MS - passed);
				} catch (InterruptedException e) {
					return;
				}
			}
			final int stop = random.nextInt(ROULETTE_FRAMES); // 멈출 칸 (화면 연출용)
			SwingUtilities.invokeLater(new Runnable() {
				public void run() {
					if (rouletteCount != no) // 취소됐으면 그리지 않는다
						return;
					lblBoardTitle.setText(name + " 룰렛 " + count + "회째");
					lblBoardResult.setText(" ");
					lblCylinder.setIcon(Res.roulette((stop + 1) % ROULETTE_FRAMES));
					rouletteBoard.setVisible(true);
					Sound.play("spin");
				}
			});
			// 두 바퀴(24칸)를 넘겨서 마지막 장면이 stop 칸이 되게 한다
			for (int i = 0; i < SPIN_MS.length; i++) {
				final int frame = (stop + 1 + i) % ROULETTE_FRAMES;
				SwingUtilities.invokeLater(new Runnable() {
					public void run() {
						if (rouletteCount != no)
							return;
						lblCylinder.setIcon(Res.roulette(frame));
					}
				});
				try {
					Thread.sleep(SPIN_MS[i]);
				} catch (InterruptedException e) {
					return;
				}
			}
			// 멈춤: 결과를 보여 주고 효과음을 낸다
			SwingUtilities.invokeLater(new Runnable() {
				public void run() {
					if (rouletteCount != no)
						return;
					// (송민근 수정: 효과음을 연출이 멈출 때로 옮김, 임동욱 제안)
					if (result.equals(Protocol.DEAD)) {
						lblCylinder.setIcon(Res.ROULETTE_BANG);
						lblBoardResult.setText("탕! 탈락");
						lblBoardResult.setForeground(Res.RED);
						Sound.play("bang");
					} else {
						lblBoardResult.setText("찰칵! 생존");
						lblBoardResult.setForeground(Res.GREEN);
						Sound.play("safe");
					}
					finishRoulette(name, result, count);
				}
			});
			try {
				Thread.sleep(ROULETTE_SHOW_MS);
			} catch (InterruptedException e) {
				return;
			}
			SwingUtilities.invokeLater(new Runnable() {
				public void run() {
					if (rouletteCount != no)
						return;
					rouletteBoard.setVisible(false);
				}
			});
		}
	}

	class CardHover extends MouseAdapter {
		private int index;

		CardHover(int index) {
			this.index = index;
		}

		@Override
		public void mouseEntered(MouseEvent e) {
			if (picked[index] == false)
				btnCards[index].setLocation(170 + index * 78, CARD_Y - HOVER_UP);
			setHover(index); // 같은 방 사람에게 칸 번호를 알린다 (F16)
		}

		@Override
		public void mouseExited(MouseEvent e) {
			if (picked[index] == false)
				btnCards[index].setLocation(170 + index * 78, CARD_Y);
			if (hoverIndex == index) // 다른 칸에 먼저 들어간 경우에는 치우지 않는다
				setHover(Protocol.HOVER_NONE);
		}
	}

	// 내가 마우스를 올린 칸을 바꾸고 보낸다 (F16). 칸이 바뀌었는지는 VoiceClient가 확인한다
	private void setHover(int index) {
		hoverIndex = index;
		network.sendHover(index);
	}

	// 다른 사람의 손 움직임 표시 (F16, NetworkClient가 부름). 빠진 사람은 손패가 없으므로 무시한다
	public void showHover(String name, int cell) {
		PlayerBox box = findBox(name);
		if (box == null || box.out)
			return;
		box.showHover(cell);
	}

	// EMOJI_MSG를 보낸 사람의 자리에 이모티콘을 띄운다 (NetworkClient가 부름)
	public void showEmoji(String name, String no) {
		PlayerBox box = findBox(name);
		if (box == null)
			return;
		try {
			int idx = Integer.parseInt(no);
			if (idx >= 0 && idx < ChatPanel.EMOJI_NAMES.length)
				box.showEmoji(idx);
		} catch (NumberFormatException e) {
			// 번호가 숫자가 아니면 표시하지 않는다 (임동욱 추가)
		}
	}

	// 말하는 사람 표시 (F15, 임동욱 추가)
	public void showTalk(String name, boolean on) {
		PlayerBox box = findBox(name);
		if (box != null)
			box.showTalk(on);
	}

	// ---------- 입력 ----------

	// 손패 버튼 하나. 누를 때마다 고르기/빼기가 바뀐다
	class CardAction implements ActionListener {
		private int index; // 몇 번째 칸인지

		CardAction(int index) {
			this.index = index;
		}

		@Override
		public void actionPerformed(ActionEvent e) {
			if (picked[index] == false && countPicked() >= MAX_PLAY) {
				showStatus("카드는 한 번에 " + MAX_PLAY + "장까지 낼 수 있습니다");
				return;
			}
			picked[index] = !picked[index];
			Sound.play("pick"); // (임동욱 추가)
			drawHand();
		}
	}

	// 내기, 의심, 아이템 버튼
	class Myaction implements ActionListener {
		@Override
		public void actionPerformed(ActionEvent e) {
			if (e.getSource() == btnPlay) {
				String cards = "";
				for (int i = 0; i < hand.size(); i++) {
					if (picked[i] == false)
						continue;
					if (cards.length() > 0)
						cards += Protocol.LIST_SEP;
					cards += hand.get(i);
				}
				if (cards.length() == 0) {
					showStatus("낼 카드를 고르세요");
					return;
				}
				request(Protocol.PLAY + Protocol.SEP + turnNo + Protocol.SEP + cards);
			} else if (e.getSource() == btnDoubt) {
				request(Protocol.DOUBT + Protocol.SEP + turnNo);
			} else if (e.getSource() == btnItem) {
				request(Protocol.USE_ITEM + Protocol.SEP + turnNo + Protocol.SEP + myItem);
			}
		}
	}

	// 배신자 칸의 고발 버튼 (임동욱 추가). no: 버튼을 눌렀을 때의 턴 번호
	// 확인 창이 떠 있는 동안 시간 초과로 턴이 넘어갔으면 보내지 않는다
	void accuse(String target, String no) {
		if (!no.equals(turnNo)) {
			showStatus("시간이 지나 고발하지 않았습니다");
			return;
		}
		request(Protocol.ACCUSE + Protocol.SEP + turnNo + Protocol.SEP + target);
	}

	String getTurnNo() {
		return turnNo;
	}

	public ChatPanel getChatPanel() {
		return chatPanel;
	}

	// 요청을 보내고 결과가 올 때까지 버튼을 꺼서 두 번 보내지 않게 한다
	private void request(String msg) {
		showStatus(" ");
		setButtons(false);
		requestTurnNo = turnNo;
		network.send(msg);
	}

	// 요청한 뒤에도 같은 턴이 이어질 때(아이템 사용, 거절) 버튼을 다시 켠다
	// 그 사이 시간 초과로 턴이 넘어갔으면 켜지 않는다
	private void resumeTurn() {
		if (myTurn && requestTurnNo.equals(turnNo))
			setButtons(true);
	}

	private int countPicked() {
		int count = 0;
		for (int i = 0; i < HAND_SIZE; i++) {
			if (picked[i])
				count++;
		}
		return count;
	}

	// 버튼을 켜고 끄는 것은 화면 편의이고, 요청이 맞는지는 서버가 다시 검사한다
	private void setButtons(boolean on) {
		btnPlay.setEnabled(on);
		btnDoubt.setEnabled(on && canDoubt);
		btnItem.setEnabled(on && itemUsed == false && myItem.length() > 0);
		if (traitorPanel != null) // 고발 버튼도 내 턴에만 켠다 (임동욱 추가)
			traitorPanel.setButton(on);
	}

	// ---------- 서버 메시지 처리 ----------

	// 게임 메시지를 명령어에 따라 나눈다 (NetworkClient가 Swing 스레드에서 부름)
	public void receive(String[] args) {
		switch (args[0]) {
		case Protocol.ROUND_START: // ROUND_START|라운드번호|테이블카드
			if (args.length >= 3)
				roundStart(args[1], args[2]);
			break;
		case Protocol.HAND: // HAND|카드,카드,... (0장이면 HAND|-)
			if (args.length >= 2)
				setHand(args[1]);
			break;
		case Protocol.TURN: // TURN|닉네임|턴번호|의심가능
			if (args.length >= 4)
				turnStart(args[1], args[2], args[3]);
			break;
		case Protocol.PLAYED: // PLAYED|닉네임|장수|남은손패수
			if (args.length >= 4)
				played(args[1], Integer.parseInt(args[2]), args[3]);
			break;
		case Protocol.REVEAL: // REVEAL|낸사람|의심한사람|카드,카드,...|결과
			if (args.length >= 5)
				reveal(args[1], args[2], args[3], args[4]);
			break;
		case Protocol.TIMER: // TIMER|남은초
			if (args.length >= 2)
				showTimer(Integer.parseInt(args[1]));
			break;
		case Protocol.TIMEOUT: // TIMEOUT|닉네임. 바로 뒤에 대신 낸 PLAYED가 온다
			timedOut = true;
			endTurn();
			if (args.length >= 2)
				addRecord(args[1] + " 시간 초과");
			break;
		case Protocol.SAFE: // SAFE|닉네임
			if (args.length >= 2)
				safe(args[1]);
			break;
		case Protocol.FORCE_CHECK: // FORCE_CHECK|닉네임. TURN 바로 뒤에 온다
			if (args.length >= 2)
				forceCheck(args[1]);
			break;
		case Protocol.ROULETTE: // ROULETTE|닉네임|결과|당긴횟수
			if (args.length >= 4)
				roulette(args[1], args[2], args[3]);
			break;
		case Protocol.ITEM: // ITEM|아이템. 라운드마다 본인에게만 온다
			if (args.length >= 2)
				setItem(args[1]);
			break;
		case Protocol.ITEM_USED: // ITEM_USED|닉네임|아이템
			if (args.length >= 3)
				itemUsed(args[1], args[2]);
			break;
		case Protocol.PEEK_RESULT: // PEEK_RESULT|대상닉네임|카드. 쓴 본인에게만 온다
			if (args.length >= 3)
				lblPeek.setText("엿본 카드: " + args[1] + "님의 " + cardName(args[2]));
			break;
		case Protocol.PLAYER_OUT: // PLAYER_OUT|닉네임|사유
			if (args.length >= 3)
				playerOut(args[1], args[2]);
			break;
		case Protocol.ROUND_END: // ROUND_END|라운드번호
			stopTurn();
			showNotice("라운드가 끝났습니다. 잠시 뒤 다음 라운드를 시작합니다");
			break;
		case Protocol.ROLE: // ROLE|역할|목표. 본인에게만 온다 (임동욱 추가)
		case Protocol.ACCUSE_RESULT: // ACCUSE_RESULT|고발자|대상|결과 (임동욱 추가)
			String line = traitorPanel.receive(args);
			if (line != null)
				addRecord(line);
			break;
		case Protocol.GAME_OVER: // GAME_OVER|승자|사유|배신자
			if (args.length >= 4)
				showResult(args[1], args[2], args[3]);
			break;
		default:
			break;
		}
	}

	private void roundStart(String roundNo, String tableCard) {
		cancelRoulette(); // 기록을 비우기 전에 남은 룰렛 결과를 반영한다
		lblRound.setText("라운드 " + roundNo);
		Sound.play("start"); // 효과음 (임동욱 추가)
		lblTableCard.setText(cardName(tableCard));
		lblTableCard.setIcon(Res.coin(tableCard)); // 동전 그림과 함께 (임동욱 추가)
		recordModel.clear(); // 기록은 이번 라운드 것만 보여 준다
		showNotice("라운드 " + roundNo + " 시작");
		clearPile();
		clearItem(); // 지난 라운드의 아이템은 없어진다. 새 아이템은 ITEM으로 온다
		lblReveal.setText(" ");
		for (int i = 0; i < MAX_PLAY; i++) {
			lblFronts[i].setVisible(false);
		}
		for (int i = 0; i < boxes.size(); i++) {
			PlayerBox box = boxes.get(i);
			if (box.out) // 탈락하거나 나간 사람은 카드를 받지 않는다
				continue;
			box.lblHand.setText("남은 카드 " + HAND_SIZE);
			box.setState("생존", Color.BLACK); // 지난 라운드의 안전 표시를 지운다
		}
	}

	// 내 손패를 새로 받았다. 고른 카드는 초기화한다
	private void setHand(String cards) {
		hand.clear();
		if (!cards.equals(Protocol.EMPTY)) {
			String[] list = cards.split(Protocol.LIST_SEP);
			for (int i = 0; i < list.length; i++) {
				hand.add(list[i]);
			}
		}
		for (int i = 0; i < HAND_SIZE; i++) {
			picked[i] = false;
		}
		drawHand();
	}

	// 손패 버튼을 다시 그린다
	private void drawHand() {
		for (int i = 0; i < HAND_SIZE; i++) {
			if (i >= hand.size()) {
				btnCards[i].setVisible(false);
				// 마우스가 올라가 있던 버튼이 사라지면 mouseExited가 오지 않을 수 있어서 직접 치운다 (F16)
				// 카드를 내서 손패가 줄 때, 탈락·게임 종료로 손패를 비울 때(setHand(EMPTY))가 여기로 온다
				if (i == hoverIndex)
					setHover(Protocol.HOVER_NONE);
				continue;
			}
			// 카드 그림을 넣고, 고른 카드는 위로 들어 올린다 (임동욱 수정)
			btnCards[i].setIcon(Res.card(hand.get(i)));
			btnCards[i].setToolTipText(cardName(hand.get(i)));
			if (picked[i])
				btnCards[i].setLocation(170 + i * 78, CARD_Y - PICK_UP);
			else
				btnCards[i].setLocation(170 + i * 78, CARD_Y);
			btnCards[i].setVisible(true);
		}
	}

	private void turnStart(String name, String no, String doubt) {
		turnNo = no;
		myTurn = name.equals(userName);
		canDoubt = doubt.equals(Protocol.YES);
		showStatus(" ");
		lblPeek.setText(" "); // 엿본 카드는 다음 TURN까지만 보여 준다
		if (myTurn)
			turnNotice = "내 차례입니다";
		else
			turnNotice = name + "님의 차례입니다";
		showNotice(turnNotice);
		showTurnBox(name);
		setButtons(myTurn);
		if (myTurn)
			Sound.play("turn"); // 효과음 (임동욱 추가)
	}

	// 카드를 냈다. 어떤 카드인지는 서버가 보내지 않으므로 뒷면으로 보여 준다
	private void played(String name, int count, String remain) {
		endTurn();
		Sound.play("play"); // 효과음 (임동욱 추가)
		pileCount += count;
		lastPlayer = name;
		String text = name + " " + count + "장 냄 (더미 " + pileCount + "장)";
		if (timedOut)
			text += " · 시간 초과";
		timedOut = false;
		lblPile.setText(text);
		addRecord(name + " " + count + "장 냄");
		for (int i = 0; i < MAX_PLAY; i++) {
			lblBacks[i].setVisible(i < count);
		}
		PlayerBox box = findBox(name);
		if (box != null)
			box.lblHand.setText("남은 카드 " + remain);
	}

	// 판정 결과. 뒤집힌 카드를 보여 주고 더미를 비운다
	private void reveal(String name, String doubter, String cards, String result) {
		endTurn();
		String text = name + "의 카드: ";
		if (result.equals(Protocol.LIE))
			text += "거짓!";
		else
			text += "진실!";
		if (doubter.equals(Protocol.EMPTY))
			text += " (강제 검사)";
		else
			text += " (의심: " + doubter + ")";
		lblReveal.setText(text);

		String[] list = cards.split(Protocol.LIST_SEP);
		String names = "";
		for (int i = 0; i < list.length; i++) {
			if (i > 0)
				names += "·";
			names += cardName(list[i]);
		}
		// 칸이 좁아서 판정 결과를 맨 앞에 적는다
		String record = "[진실] ";
		if (result.equals(Protocol.LIE))
			record = "[거짓] ";
		record += name + " " + names;
		if (doubter.equals(Protocol.EMPTY))
			record += " (강제 검사)";
		else
			record += " (의심 " + doubter + ")";
		addRecord(record);
		for (int i = 0; i < MAX_PLAY; i++) {
			if (i < list.length) {
				lblFronts[i].setIcon(Res.MINI_BACK); // 뒷면에서 시작해 FlipThread가 뒤집는다 (임동욱 수정)
			}
			lblFronts[i].setVisible(i < list.length);
		}
		clearPile();
		revealCount++;
		lastRevealTime = System.currentTimeMillis(); // 룰렛 연출이 뒤집기 뒤에 시작하게 시각을 남긴다
		if (doubter.equals(Protocol.EMPTY)) // 강제 검사는 바로 뒤집고, 의심이면 의심 소리
			Sound.play("flip");
		else
			Sound.play("doubt");
		new FlipThread(list, revealCount, result.equals(Protocol.LIE)).start(); // 카드 뒤집기 연출 (임동욱 추가)
	}

	private void showTimer(int remain) {
		lblTimer.setText(String.valueOf(remain));
		if (myTurn && remain > 0 && remain <= HURRY_SECONDS)
			Sound.play("tick"); // 내 차례에 시간이 얼마 안 남았을 때만 (임동욱 추가)
		if (remain <= HURRY_SECONDS)
			lblTimer.setForeground(COLOR_DEAD);
		else
			lblTimer.setForeground(COLOR_TEXT); // 펠트 위 글자색 (임동욱 수정)
	}

	private void safe(String name) {
		addRecord(name + " 안전 (손패 소진)");
		PlayerBox box = findBox(name);
		if (box != null)
			box.setState("안전", COLOR_SAFE);
	}

	private void forceCheck(String name) {
		if (myTurn && canDoubt)
			turnNotice = "강제 검사: 의심하거나 카드를 내세요. 내면 바로 공개됩니다";
		else if (myTurn)
			turnNotice = "강제 검사: 카드를 내면 바로 공개됩니다";
		else
			turnNotice = name + "님의 차례입니다 (강제 검사: 내면 바로 공개)";
		showNotice(turnNotice);
	}

	// 룰렛 결과. 판을 띄워 연출하고, 글자와 기록은 연출이 멈출 때 finishRoulette에서 바꾼다
	// 서버는 3초 뒤 PLAYER_OUT과 다음 진행을 보내므로 연출은 그 전에 끝난다
	private void roulette(String name, String result, String count) {
		cancelRoulette(); // 이전 연출이 남아 있으면 정리한다 (rouletteCount++)
		pendName = name;
		pendResult = result;
		pendCount = count;
		rouletteDone = false;
		PlayerBox box = findBox(name);
		if (box != null)
			box.pullTotal++; // 결과 화면용 기록은 바로 센다
		endTurn(); // 기다리는 동안 눌러도 서버가 무시하므로 화면에서도 버튼을 끈다
		new RouletteThread(name, result, count, rouletteCount).start();
	}

	// 연출이 멈출 때(또는 취소될 때) 룰렛 결과를 글자·기록·플레이어 칸에 반영한다
	// 바로 뒤에 ROUND_END 안내가 올 수 있으므로 안내 문구 대신 테이블 왼쪽 아래에 남긴다
	private void finishRoulette(String name, String result, String count) {
		if (rouletteDone) // 이미 반영했으면 다시 하지 않는다
			return;
		rouletteDone = true;
		lblRoulette.setText("룰렛: " + name);
		if (result.equals(Protocol.DEAD)) {
			lblRouletteResult.setText("탕! 탈락 (" + count + "회째)");
			lblRouletteResult.setForeground(COLOR_DEAD);
			addRecord(name + " 룰렛 " + count + "회째: 탕!");
		} else {
			lblRouletteResult.setText("찰칵, 생존 (" + count + "회째)");
			lblRouletteResult.setForeground(COLOR_SAFE);
			addRecord(name + " 룰렛 " + count + "회째: 생존");
		}
		PlayerBox box = findBox(name);
		if (box != null)
			box.lblPull.setText("룰렛 " + count + "회");
	}

	// 진행 중인 룰렛 연출을 멈추고 판을 숨긴다. 결과를 아직 반영하지 않았으면 바로 반영한다
	private void cancelRoulette() {
		rouletteCount++;
		rouletteBoard.setVisible(false);
		finishRoulette(pendName, pendResult, pendCount);
	}

	// 누가 아이템을 썼다. 안내하고, 화면에 남는 효과(방향, 당긴 횟수)를 반영한다
	private void itemUsed(String name, String kind) {
		addRecord(name + " " + itemName(kind) + " 사용");
		PlayerBox box = findBox(name);
		if (box != null) {
			for (int i = 0; i < ITEM_KINDS.length; i++) {
				if (ITEM_KINDS[i].equals(kind))
					box.itemCounts[i]++;
			}
		}
		if (kind.equals(Protocol.REVERSE)) {
			forward = !forward;
			if (forward)
				lblDirection.setText("턴 방향 →");
			else
				lblDirection.setText("턴 방향 ←");
		} else if (kind.equals(Protocol.RELOAD)) {
			if (box != null)
				box.lblPull.setText("룰렛 0회"); // 재장전하면 당긴 횟수도 처음부터 센다 (rules.md 5장)
		}
		// 턴은 그대로이므로 차례·강제 검사 안내를 뒤에 이어서 보여 준다
		showNotice(name + "님 " + itemName(kind) + " 사용 · " + turnNotice);
		if (name.equals(userName)) {
			itemUsed = true;
			lblItem.setText(itemName(kind) + " 사용함");
			resumeTurn(); // 이어서 카드를 내거나 의심할 수 있다
		}
	}

	private void setItem(String kind) {
		myItem = kind;
		itemUsed = false;
		lblItem.setText("아이템: " + itemName(kind));
		// 버튼이 꺼져 있으면 Swing이 아이콘을 흐리게 그리므로, 내 차례에 쓸 수 있을 때만 또렷하게 보인다
		btnItem.setIcon(Res.item(kind));
	}

	private void clearItem() {
		myItem = "";
		itemUsed = false;
		btnItem.setEnabled(false);
		btnItem.setIcon(null);
		lblItem.setText("아이템: 없음");
	}

	// 룰렛 탈락과 연결 끊김을 다르게 표시한다
	private void playerOut(String name, String reason) {
		// 룰렛 연출 중에 다른 사람이 나가면 서버가 미뤄 둔 PLAYER_OUT(룰렛 탈락)을 먼저 보낸다.
		// 연출이 멈출 때까지 기다리면 "탈락" 기록이 "룰렛 n회째" 기록보다 먼저 들어가 순서가 거꾸로 되므로 결과를 먼저 반영한다
		finishRoulette(pendName, pendResult, pendCount);
		traitorPanel.removeTarget(name); // 빠진 사람은 고발할 수 없다 (임동욱 추가)
		if (reason.equals(Protocol.OUT_ROULETTE))
			addRecord(name + " 탈락 (룰렛)");
		else
			addRecord(name + " 나감 (연결 끊김)");
		PlayerBox box = findBox(name);
		if (box != null) {
			if (box.out == false)
				outBoxes.add(box);
			box.out = true;
			if (reason.equals(Protocol.OUT_ROULETTE))
				box.result = "룰렛 탈락";
			else
				box.result = "연결 끊김";
			box.lblHand.setText("남은 카드 0");
			box.setBackground(COLOR_OUT_BOX);
			box.setTurn(false);
			box.showHover(Protocol.HOVER_NONE); // 밝은 칸이 남지 않게 끈다. 이후 손 움직임은 showHover가 무시한다 (F16)
			if (reason.equals(Protocol.OUT_ROULETTE))
				box.setState("탈락 (룰렛)", COLOR_DEAD);
			else
				box.setState("나감 (연결 끊김)", COLOR_LEFT);
		}
		if (name.equals(lastPlayer)) { // 직전에 낸 사람이 빠지면 더미를 비우므로 의심할 수 없다 (rules.md 7장)
			clearPile();
			canDoubt = false;
			btnDoubt.setEnabled(false);
		}
		if (name.equals(userName)) { // 내가 탈락: 손패를 치우고 게임이 끝날 때까지 관전한다
			watching = true;
			endTurn();
			setHand(Protocol.EMPTY);
			clearItem();
			showNotice("탈락했습니다");
		}
	}

	// 차례인 사람 칸만 강조한다. 아무도 없으면 ""
	private void showTurnBox(String name) {
		for (int i = 0; i < boxes.size(); i++) {
			boxes.get(i).setTurn(boxes.get(i).name.equals(name));
		}
	}

	// 라운드나 게임이 끝나 아무의 차례도 아닐 때
	private void stopTurn() {
		endTurn();
		showTurnBox("");
		lblTimer.setText("-");
		lblTimer.setForeground(COLOR_TEXT);
	}

	// 게임 종료. 테이블과 손패 자리를 치우고 결과를 보여 준다. 라운드 기록은 볼 수 있게 그대로 둔다
	private void showResult(String winner, String reason, String traitor) {
		cancelRoulette(); // 룰렛 판이 결과 화면 위에 남지 않게 한다
		gameOver = true;
		if (winner.equals(userName)) { // 효과음과 결과 배경음악. 짧은 효과음이 곡 위에 겹쳐 울린다 (임동욱 추가)
			Sound.play("win");
			Sound.playBgm("win");
		} else {
			Sound.play("lose");
			Sound.playBgm("lose");
		}
		watching = false; // 게임이 끝났으므로 안내 앞의 관전 표시를 뺀다
		setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE); // X를 눌러도 프로그램을 끝내지 않는다
		stopTurn();
		showStatus(" ");
		setHand(Protocol.EMPTY);

		// 겹친 자리의 것들은 다시 그려질 때 결과 위로 올라올 수 있어서 숨긴다
		table.setVisible(false);
		lblNotice.setVisible(false);
		PlayerBox myBox = findBox(userName);
		if (myBox != null)
			myBox.setVisible(false);
		lblPeek.setVisible(false);
		btnPlay.setVisible(false);
		btnDoubt.setVisible(false);
		lblItem.setVisible(false);
		btnItem.setVisible(false);

		resultView.showResult(winner, reason, traitor, makeRows(winner));
		resultView.setVisible(true);
	}

	// 순위대로 정렬한 결과 줄. 승자, (남아 있는 다른 사람), 늦게 빠진 사람 순서
	private Vector<String[]> makeRows(String winner) {
		Vector<PlayerBox> order = new Vector<PlayerBox>();
		PlayerBox first = findBox(winner);
		if (first != null)
			order.add(first);
		for (int i = 0; i < boxes.size(); i++) { // 배신자 승리처럼 승자 말고도 남아 있을 수 있다
			if (boxes.get(i) != first && boxes.get(i).out == false)
				order.add(boxes.get(i));
		}
		for (int i = outBoxes.size() - 1; i >= 0; i--) {
			if (outBoxes.get(i) != first)
				order.add(outBoxes.get(i));
		}

		Vector<String[]> rows = new Vector<String[]>();
		for (int i = 0; i < order.size(); i++) {
			PlayerBox box = order.get(i);
			String[] row = { box.name, box.result, box.pullTotal + "회", itemText(box) };
			rows.add(row);
		}
		return rows;
	}

	// 쓴 아이템을 "엿보기 2 · 재장전 1"처럼 적는다
	private String itemText(PlayerBox box) {
		String text = "";
		for (int i = 0; i < ITEM_KINDS.length; i++) {
			if (box.itemCounts[i] == 0)
				continue;
			if (text.length() > 0)
				text += " · ";
			text += itemName(ITEM_KINDS[i]) + " " + box.itemCounts[i];
		}
		if (text.length() == 0)
			text = "없음";
		return text;
	}

	// 숨겨 둔 대기실을 다시 보여 주고 이 창을 닫는다. 서버에 보낼 메시지는 없다
	// 대기실의 참가자 정보는 숨겨져 있는 동안 받은 ROOM_INFO로 이미 최신이다
	public void backToRoom() {
		cancelRoulette();
		setHover(Protocol.HOVER_NONE); // 창을 닫으면 mouseExited가 오지 않으므로 손 움직임을 치운다 (F16)
		network.setGameView(null); // 이후의 ERROR는 대기실 상태 줄에 뜬다
		waiting.setLocation(getLocation());
		waiting.setVisible(true);
		Res.fadeIn(waiting); // 화면 전환 페이드 (임동욱 추가)
		Sound.playBgm("room"); // (임동욱 추가)
		dispose();
	}

	// 결과 화면의 나가기: 방에서 나가 로비로 간다
	public void leaveRoom() {
		setHover(Protocol.HOVER_NONE); // (F16) backToRoom과 같은 이유
		network.setGameView(null);
		waiting.setLocation(getLocation()); // 로비가 대기실 위치에 뜨므로 이 창 자리로 맞춘다
		waiting.leaveRoom();
		dispose();
	}

	// 이번 턴이 끝났으므로 다음 TURN이 올 때까지 버튼을 끈다
	private void endTurn() {
		myTurn = false;
		setButtons(false);
	}

	private void clearPile() {
		pileCount = 0;
		lastPlayer = "";
		lblPile.setText("낸 카드 없음");
		for (int i = 0; i < MAX_PLAY; i++) {
			lblBacks[i].setVisible(false);
		}
	}

	// ERROR 사유를 상태 줄에 표시. 아직 내 턴이면 다시 할 수 있게 버튼을 켠다
	public void showError(String reason) {
		showStatus(reason);
		resumeTurn();
	}

	// 라운드 기록에 한 줄 추가하고 맨 아래 줄이 보이게 스크롤한다
	// 방 전체가 받은 메시지만 적는다 (엿본 카드처럼 나만 아는 것은 넣지 않는다)
	private void addRecord(String line) {
		recordModel.addElement(line);
		recordList.ensureIndexIsVisible(recordModel.getSize() - 1);
	}

	private void showNotice(String msg) {
		if (watching)
			msg = "[관전 중] " + msg;
		lblNotice.setText(msg);
	}

	private void showStatus(String msg) {
		lblStatus.setText(msg);
	}

	private PlayerBox findBox(String name) {
		for (int i = 0; i < boxes.size(); i++) {
			if (boxes.get(i).name.equals(name))
				return boxes.get(i);
		}
		return null;
	}

	private Color cardColor(String code) {
		switch (code) {
		case Protocol.GOLD:
			return COLOR_GOLD;
		case Protocol.SILVER:
			return COLOR_SILVER;
		case Protocol.BRONZE:
			return COLOR_BRONZE;
		case Protocol.WILD:
			return COLOR_WILD;
		}
		return COLOR_BOX;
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

	// 아이템 코드를 화면에 보일 이름으로 바꾼다 (rules.md 5장)
	private String itemName(String code) {
		switch (code) {
		case Protocol.PEEK:
			return "엿보기";
		case Protocol.REVERSE:
			return "역회전";
		case Protocol.RELOAD:
			return "재장전";
		}
		return code;
	}
}
