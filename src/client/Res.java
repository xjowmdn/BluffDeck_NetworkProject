package client;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Image;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextPane;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.border.Border;
import javax.swing.border.TitledBorder;

import common.Protocol;

// 여러 화면이 같이 쓰는 색상, 글꼴, 그림 (F14)
// 그림은 images 폴더, 글꼴은 fonts 폴더에서 읽는다. Eclipse에서 실행하면 프로젝트 폴더가 기준 위치이다.
// 그림은 1배 크기로 그린 도트를 정확히 2배로 키워 저장해 두었으므로, 화면에서는 크기를 바꾸지 않고 그대로 그린다.
public class Res {

	// ---------- 색상 (도트 그림과 같은 팔레트) ----------
	public static final Color INK = new Color(26, 20, 34); // 테두리, 진한 글자
	public static final Color CREAM = new Color(246, 236, 206); // 나무 위 글자
	public static final Color PAPER = new Color(232, 214, 172); // 입력칸, 목록 배경
	public static final Color PAPER_DARK = new Color(200, 168, 120);
	public static final Color WOOD_DARK = new Color(40, 22, 16);
	public static final Color WOOD = new Color(96, 58, 36);
	public static final Color WOOD_MID = new Color(128, 82, 50); // 버튼
	public static final Color WOOD_LIGHT = new Color(160, 108, 66);
	public static final Color GOLD = new Color(252, 206, 82); // 제목
	public static final Color GOLD_DARK = new Color(176, 104, 30);
	public static final Color RED = new Color(190, 52, 58);
	public static final Color GREEN = new Color(84, 170, 96);
	public static final Color FELT = new Color(20, 62, 58);

	// ---------- 글꼴: Galmuri11 (도트 글꼴, SIL OFL 1.1) ----------
	// 도트 글꼴은 12의 배수 크기에서 선명하게 보인다
	private static final Font BASE = loadFont("fonts/Galmuri11.ttf");
	private static final Font BASE_BOLD = loadFont("fonts/Galmuri11-Bold.ttf");
	public static final Font FONT_NORMAL = BASE.deriveFont(12f);
	public static final Font FONT_BOLD = BASE_BOLD.deriveFont(12f);
	public static final Font FONT_TITLE = BASE_BOLD.deriveFont(24f);
	public static final Font FONT_BIG = BASE_BOLD.deriveFont(48f);

	// ---------- 그림 ----------
	public static final Image BACKGROUND = new ImageIcon("images/background.png").getImage(); // 960x540
	public static final ImageIcon LOGO = new ImageIcon("images/logo.png"); // 제목 글자
	public static final Image TABLE = new ImageIcon("images/table.png").getImage(); // 670x166
	public static final ImageIcon CARD_BACK = new ImageIcon("images/card_back.png"); // 72x104
	public static final ImageIcon MINI_BACK = new ImageIcon("images/mini_back.png"); // 30x42
	public static final ImageIcon ROULETTE_BANG = new ImageIcon("images/roulette_bang.png"); // 룰렛 탈락 표시 80x80 (송민근 추가)

	public static final ImageIcon VOICE = new ImageIcon("images/voice.png"); // 말하는 사람 표시 24x24

	// 카드 코드(GOLD, SILVER, BRONZE, WILD)로 그림을 찾는다. 파일 이름은 코드를 소문자로 바꾼 것
	public static ImageIcon card(String code) {
		return new ImageIcon("images/card_" + code.toLowerCase() + ".png"); // 72x104
	}

	public static ImageIcon mini(String code) {
		return new ImageIcon("images/mini_" + code.toLowerCase() + ".png"); // 30x42
	}

	// 이모티콘 번호(0~5)의 그림 (32x32)
	public static ImageIcon emoji(int no) {
		return new ImageIcon("images/emoji_" + no + ".png");
	}

	// 카드를 뒤집는 동안 보여 줄 좁아진 그림. 도트가 번지지 않게 SCALE_REPLICATE로 줄인다
	public static ImageIcon narrow(ImageIcon icon, int width) {
		Image img = icon.getImage().getScaledInstance(width, icon.getIconHeight(), Image.SCALE_REPLICATE);
		return new ImageIcon(img);
	}

	public static ImageIcon coin(String code) {
		return new ImageIcon("images/coin_" + code.toLowerCase() + ".png"); // 32x32
	}

	// 룰렛 실린더를 30도씩 돌린 그림 12장 중 i번째 (80x80) (송민근 추가)
	// 파일 이름은 두 자리 번호(roulette_00 ~ roulette_11). 범위를 벗어나면 0번을 준다
	public static ImageIcon roulette(int i) {
		if (i < 0 || i > 11)
			i = 0;
		String no = "" + i;
		if (i < 10)
			no = "0" + i;
		return new ImageIcon("images/roulette_" + no + ".png");
	}

	// 아이템 종류(Protocol.PEEK, REVERSE, RELOAD)의 아이콘 (32x32) (송민근 추가)
	// 파일 이름은 종류를 소문자로 바꾼 것(item_peek 등). 그 밖의 값이면 그림이 없으므로 null
	public static ImageIcon item(String kind) {
		if (Protocol.PEEK.equals(kind) || Protocol.REVERSE.equals(kind) || Protocol.RELOAD.equals(kind))
			return new ImageIcon("images/item_" + kind.toLowerCase() + ".png");
		return null;
	}

	// 글꼴 파일을 읽는다. 파일이 없으면 기본 글꼴로 대신한다
	private static Font loadFont(String path) {
		try {
			return Font.createFont(Font.TRUETYPE_FONT, new File(path));
		} catch (Exception e) {
			System.out.println("글꼴을 읽지 못함: " + path);
			return new Font("Dialog", Font.PLAIN, 12);
		}
	}

	// ---------- 배경 그림을 그리는 패널 (contentPane으로 쓴다) ----------
	public static class ImagePanel extends JPanel {
		private static final long serialVersionUID = 1L;
		private Image image;

		public ImagePanel(Image image) {
			this.image = image;
		}

		@Override
		protected void paintComponent(Graphics g) {
			super.paintComponent(g);
			g.drawImage(image, 0, 0, this);
		}
	}

	// ---------- 내용 묶음 뒤에 까는 판 ----------
	// 나무 배경 위에서 글자가 잘 읽히도록 어두운 판을 깔고, 도트 느낌의 테두리와 모서리 장식을 그린다
	public static class Board extends JPanel {
		private static final long serialVersionUID = 1L;

		public Board() {
			setOpaque(false);
			setLayout(null);
		}

		@Override
		protected void paintComponent(Graphics g) {
			int w = getWidth();
			int h = getHeight();
			g.setColor(new Color(18, 10, 10, 215)); // 살짝 비치는 어두운 판
			g.fillRect(2, 2, w - 4, h - 4);
			g.setColor(INK);
			g.drawRect(0, 0, w - 1, h - 1);
			g.drawRect(1, 1, w - 3, h - 3);
			g.setColor(WOOD_LIGHT);
			g.drawRect(4, 4, w - 9, h - 9);
			// 네 모서리 금장
			int[][] corner = { { 0, 0 }, { w - 8, 0 }, { 0, h - 8 }, { w - 8, h - 8 } };
			for (int i = 0; i < corner.length; i++) {
				g.setColor(GOLD_DARK);
				g.fillRect(corner[i][0], corner[i][1], 8, 8);
				g.setColor(GOLD);
				g.fillRect(corner[i][0] + 2, corner[i][1] + 2, 4, 4);
			}
		}
	}

	// 판을 만들어 맨 뒤에 붙인다. 먼저 add 한 부품이 위에 그려지므로 다른 부품을 다 붙인 뒤에 부른다
	public static void addBoard(Container container, int x, int y, int w, int h) {
		Board board = new Board();
		board.setBounds(x, y, w, h);
		container.add(board);
	}

	// ---------- 목록 한 줄을 칸 모양으로 그리기 ----------
	// JList는 줄마다 이 클래스의 getListCellRendererComponent()로 그릴 라벨을 받아 간다.
	// 글자 내용을 보고 아이콘을 붙인다: 게임 중인 방은 동화, 대기 중인 방과 방장은 금화, 다른 참가자는 은화
	public static class RowRenderer extends DefaultListCellRenderer {
		private static final long serialVersionUID = 1L;
		private static final Color ROW_A = PAPER;
		private static final Color ROW_B = new Color(222, 202, 156); // 한 줄씩 번갈아 색을 바꾼다
		private ImageIcon gold = coin(Protocol.GOLD);
		private ImageIcon silver = coin(Protocol.SILVER);
		private ImageIcon busy = coin(Protocol.BRONZE); // 게임 중인 방

		@Override
		public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected,
				boolean focus) {
			JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, selected, focus);
			String text = String.valueOf(value);
			label.setFont(FONT_BOLD);
			label.setForeground(INK);
			label.setBackground(index % 2 == 0 ? ROW_A : ROW_B);
			if (selected)
				label.setBackground(GOLD);
			label.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 2, 0, PAPER_DARK),
					BorderFactory.createEmptyBorder(4, 8, 4, 8)));
			label.setIconTextGap(10);
			if (text.startsWith("("))
				label.setIcon(null); // "(만들어진 방이 없습니다)" 같은 안내 줄
			else if (text.contains("게임 중"))
				label.setIcon(busy);
			else if (text.contains("대기 중") || text.contains("(방장)"))
				label.setIcon(gold);
			else
				label.setIcon(silver);
			return label;
		}
	}

	// ---------- 화면 전환 페이드 ----------
	// 창 전체를 덮는 유리판(glass pane)에 어두운 막을 그리고, 스레드가 막을 점점 투명하게 만든다
	public static class FadePane extends JComponent {
		private static final long serialVersionUID = 1L;
		// 페이드 스레드가 바꾸고 화면 스레드가 그릴 때 읽으므로 volatile (강의자료 07)
		volatile int alpha = 255;

		@Override
		protected void paintComponent(Graphics g) {
			g.setColor(new Color(10, 6, 8, alpha));
			g.fillRect(0, 0, getWidth(), getHeight());
		}
	}

	// 창을 보여 준 직후에 부른다. 약 0.2초 동안 어두운 막이 걷힌다
	public static void fadeIn(JFrame frame) {
		final FadePane pane = new FadePane();
		frame.setGlassPane(pane);
		pane.setVisible(true);
		new Thread() {
			public void run() {
				for (int a = 255; a > 0; a -= 32) {
					pane.alpha = a;
					pane.repaint(); // repaint는 다른 스레드에서 불러도 된다
					try {
						Thread.sleep(25);
					} catch (InterruptedException e) {
						break;
					}
				}
				SwingUtilities.invokeLater(new Runnable() {
					public void run() {
						pane.setVisible(false); // 막을 치워서 마우스 입력이 다시 아래 화면으로 가게 한다
					}
				});
			}
		}.start();
	}

	// ---------- 효과음 켜기·끄기 ----------
	// 대기실과 게임 화면의 체크박스가 같은 모델(체크 상태)을 같이 쓴다. 한쪽에서 바꾸면 다른 쪽도 바뀐다
	// 따로 두면 게임에서 끈 것이 숨어 있던 대기실 체크박스에는 켜진 채로 남는다
	// 처음에는 체크된 상태(켜짐)로 시작한다. Sound, VoiceClient의 처음 값도 켜짐이다
	private static final JToggleButton.ToggleButtonModel SOUND_MODEL = checkedModel();
	private static final JToggleButton.ToggleButtonModel VOICE_MODEL = checkedModel();
	private static final JToggleButton.ToggleButtonModel BGM_MODEL = checkedModel();

	private static JToggleButton.ToggleButtonModel checkedModel() {
		JToggleButton.ToggleButtonModel model = new JToggleButton.ToggleButtonModel();
		model.setSelected(true);
		return model;
	}

	public static JCheckBox makeSoundCheck() {
		final JCheckBox chk = new JCheckBox("효과음");
		chk.setModel(SOUND_MODEL);
		chk.addActionListener(new ActionListener() { // 사용자가 눌렀을 때만 불린다
			public void actionPerformed(ActionEvent e) {
				Sound.setOn(chk.isSelected());
			}
		});
		return chk;
	}

	// 음성 듣기 켜기·끄기. 한 PC에서 창을 여러 개 켤 때 소리가 겹치지 않게 창마다 끌 수 있다 (계획서 11장)
	public static JCheckBox makeVoiceCheck() {
		final JCheckBox chk = new JCheckBox("음성 듣기");
		chk.setModel(VOICE_MODEL);
		chk.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				VoiceClient.setListen(chk.isSelected());
			}
		});
		return chk;
	}

	// 배경음악 켜기·끄기. 한 PC에서 창을 여러 개 켜면 음악이 겹치므로 창마다 끌 수 있다
	public static JCheckBox makeBgmCheck() {
		final JCheckBox chk = new JCheckBox("배경음악");
		chk.setModel(BGM_MODEL);
		chk.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				Sound.setBgmOn(chk.isSelected());
			}
		});
		return chk;
	}

	// ---------- 화면 꾸미기 ----------

	// 패널 안의 부품을 하나씩 돌면서 글꼴과 색을 바꾼다. 패널 안에 패널이 있으면 그 안도 바꾼다
	// 화면을 다 만든 뒤에 한 번 부르면 된다.
	public static void decorate(Container container) {
		Component[] list = container.getComponents();
		for (int i = 0; i < list.length; i++) {
			Component c = list[i];
			if (c instanceof JButton) {
				styleButton((JButton) c);
			} else if (c instanceof JCheckBox) {
				JCheckBox chk = (JCheckBox) c;
				chk.setOpaque(false);
				chk.setFocusPainted(false);
				chk.setForeground(CREAM);
				chk.setFont(FONT_BOLD);
			} else if (c instanceof JLabel) {
				styleLabel((JLabel) c);
			} else if (c instanceof JTextField) {
				JTextField txt = (JTextField) c;
				txt.setFont(FONT_NORMAL);
				txt.setBackground(PAPER);
				txt.setForeground(INK);
				txt.setCaretColor(INK);
				txt.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(INK, 2),
						BorderFactory.createEmptyBorder(2, 6, 2, 6)));
			} else if (c instanceof JScrollPane) {
				JScrollPane sp = (JScrollPane) c;
				sp.setBorder(BorderFactory.createLineBorder(INK, 2));
				sp.getViewport().setBackground(PAPER);
				styleView(sp.getViewport().getView());
			} else if (c instanceof JComboBox) {
				c.setFont(FONT_NORMAL);
			} else if (c instanceof ImagePanel) {
				decorate((ImagePanel) c); // 그림 패널(테이블) 안의 글자도 바꾼다
			} else if (c instanceof JPanel && ((JPanel) c).getBorder() instanceof TitledBorder) {
				// 제목 테두리가 있는 패널(채팅, 배신자 칸)만 바꾼다. 플레이어 칸처럼 색이 정해진 패널은 그대로 둔다
				JPanel panel = (JPanel) c;
				panel.setOpaque(false); // 뒤의 배경이 보이게 한다
				TitledBorder tb = (TitledBorder) panel.getBorder();
				tb.setTitleColor(GOLD);
				tb.setTitleFont(FONT_BOLD);
				tb.setBorder(BorderFactory.createLineBorder(WOOD_LIGHT, 2));
				decorate(panel);
			}
		}
	}

	// 꾸민 버튼을 누르면 딸깍 소리를 낸다. 모든 버튼이 같은 리스너 하나를 같이 쓴다
	private static final ActionListener CLICK = new ActionListener() {
		public void actionPerformed(ActionEvent e) {
			Sound.play("click");
		}
	};

	// 나무 판자 모양 버튼: 위·왼쪽은 밝게, 아래·오른쪽은 어둡게 테두리를 그려 튀어나와 보이게 한다
	public static void styleButton(JButton b) {
		b.addActionListener(CLICK);
		b.setFont(FONT_BOLD);
		b.setForeground(CREAM);
		b.setBackground(WOOD_MID);
		b.setContentAreaFilled(false); // 운영체제 기본 버튼 모양 대신
		b.setOpaque(true); // setBackground 색으로 칠한다
		b.setFocusPainted(false);
		Border bevel = BorderFactory.createMatteBorder(2, 2, 0, 0, WOOD_LIGHT);
		Border shadow = BorderFactory.createMatteBorder(0, 0, 3, 2, WOOD_DARK);
		b.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(INK, 2),
				BorderFactory.createCompoundBorder(shadow, bevel)));
	}

	// 글자 크기는 원래 크기에 맞춰 12, 24, 48 중 하나로 바꾼다. 큰 글자는 제목이므로 금색
	private static void styleLabel(JLabel l) {
		int size = l.getFont().getSize();
		if (size >= 40) {
			l.setFont(FONT_BIG);
			l.setForeground(GOLD);
		} else if (size >= 20) {
			l.setFont(FONT_TITLE);
			l.setForeground(GOLD);
		} else {
			l.setFont(FONT_BOLD);
			l.setForeground(CREAM);
		}
	}

	// 스크롤 안의 목록, 채팅창
	private static void styleView(Component view) {
		if (view == null)
			return;
		view.setFont(FONT_NORMAL);
		view.setBackground(PAPER);
		view.setForeground(INK);
		if (view instanceof JList) {
			((JList<?>) view).setSelectionBackground(GOLD);
			((JList<?>) view).setSelectionForeground(INK);
		}
		if (view instanceof JTextPane) // 채팅 칸 (임동욱 수정: JTextArea에서 바꿈)
			((JTextPane) view).setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 4));
	}
}
