package client;

import java.awt.Color;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.Vector;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

import common.Protocol;

// 게임 결과 화면. 새 창이 아니라 GameView의 테이블과 손패 자리에 붙는 패널이다.
// 승자·사유·배신자, 순위, 사람별 기록을 보여 준다. 값은 GameView가 게임 동안 모은 것을 받는다.
public class ResultView extends JPanel {

	private static final long serialVersionUID = 1L;

	private static final int MAX_ROW = 4; // 최대 인원 (rules.md 1장)
	private static final int[] COL_X = { 25, 80, 235, 385, 455 }; // 순위, 닉네임, 결과, 룰렛, 아이템 칸의 위치
	private static final int[] COL_W = { 50, 150, 145, 65, 205 };
	private static final String[] COL_NAME = { "순위", "닉네임", "결과", "룰렛", "쓴 아이템" };

	// 색과 글꼴: 공용 클래스 Res의 팔레트와 도트 글꼴 (임동욱 수정)
	private static final Color COLOR_BACK = new Color(30, 18, 14);
	private static final Color COLOR_LINE = Res.GOLD_DARK;
	private static final Color COLOR_FIRST = Res.GOLD; // 1위 글자색
	private static final Font FONT_WINNER = Res.FONT_BIG;
	private static final Font FONT_REASON = Res.FONT_TITLE;
	private static final Font FONT_HEAD = Res.FONT_BOLD;
	private static final Font FONT_ROW = Res.FONT_NORMAL;

	private GameView gameView; // 버튼을 누르면 화면을 바꿔 줄 곳
	private JLabel lblWinner;
	private JLabel lblReason; // 사유와 배신자
	private JLabel[][] lblRows = new JLabel[MAX_ROW][COL_X.length];
	private Font[] rowFont = new Font[COL_X.length]; // decorate가 정해 준 줄의 글꼴과 글자색을 열마다 저장. 1위 강조를 되돌릴 때 쓴다
	private Color[] rowColor = new Color[COL_X.length];
	private JButton btnRoom;
	private JButton btnLeave;

	public ResultView(GameView gameView) {
		this.gameView = gameView;
		setLayout(null);
		setBackground(COLOR_BACK);
		setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Res.INK, 2),
				BorderFactory.createLineBorder(COLOR_LINE, 2))); // 도트 느낌의 두 겹 테두리 (임동욱 수정)

		lblWinner = new JLabel("");
		lblWinner.setFont(FONT_WINNER);
		lblWinner.setHorizontalAlignment(SwingConstants.CENTER);
		lblWinner.setBounds(10, 10, 650, 56);
		add(lblWinner);

		lblReason = new JLabel("");
		lblReason.setFont(FONT_REASON);
		lblReason.setHorizontalAlignment(SwingConstants.CENTER);
		lblReason.setBounds(10, 62, 650, 28);
		add(lblReason);

		for (int c = 0; c < COL_X.length; c++) {
			JLabel lblHead = new JLabel(COL_NAME[c]);
			lblHead.setFont(FONT_HEAD);
			lblHead.setBounds(COL_X[c], 108, COL_W[c], 24);
			add(lblHead);
			for (int r = 0; r < MAX_ROW; r++) {
				lblRows[r][c] = new JLabel("");
				lblRows[r][c].setFont(FONT_ROW);
				lblRows[r][c].setBounds(COL_X[c], 138 + r * 30, COL_W[c], 24);
				add(lblRows[r][c]);
			}
		}

		Myaction action = new Myaction();
		btnRoom = new JButton("대기실로");
		btnRoom.setBounds(195, 285, 130, 38);
		btnRoom.addActionListener(action);
		add(btnRoom);

		btnLeave = new JButton("나가기");
		btnLeave.setBounds(345, 285, 130, 38);
		btnLeave.addActionListener(action);
		add(btnLeave);
		Res.decorate(this); // 글자는 크림색, 버튼은 나무 판자 모양 (임동욱 추가)
		for (int c = 0; c < COL_X.length; c++) { // decorate가 바꾼 뒤의 값을 열마다 기억해 둔다
			rowFont[c] = lblRows[0][c].getFont();
			rowColor[c] = lblRows[0][c].getForeground();
		}
	}

	class Myaction implements ActionListener {
		@Override
		public void actionPerformed(ActionEvent e) {
			if (e.getSource() == btnRoom)
				gameView.backToRoom();
			else if (e.getSource() == btnLeave)
				gameView.leaveRoom();
		}
	}

	// GAME_OVER의 승자, 사유, 배신자와 순위대로 정렬된 줄(닉네임, 결과, 룰렛, 아이템)을 채운다
	public void showResult(String winner, String reason, String traitor, Vector<String[]> rows) {
		if (winner.equals(Protocol.EMPTY))
			lblWinner.setText("승자 없음");
		else
			lblWinner.setText("승자: " + winner);

		String text = reason;
		if (reason.equals(Protocol.WIN_LAST)) {
			if (winner.equals(Protocol.EMPTY)) // 승자가 없으면(생존자 0명) 마지막 생존이 아니다
				text = "생존자 없음";
			else
				text = "마지막 생존";
		}
		else if (reason.equals(Protocol.WIN_TRAITOR))
			text = "배신자 승리";
		if (!traitor.equals(Protocol.EMPTY)) // 배신자 모드가 아니면 "-"
			text += " · 배신자: " + traitor;
		lblReason.setText(text);

		for (int r = 0; r < rows.size() && r < MAX_ROW; r++) {
			String[] row = rows.get(r);
			lblRows[r][0].setText((r + 1) + "위");
			for (int c = 0; c < row.length; c++) {
				lblRows[r][c + 1].setText(row[c]); // 0번 칸은 순위라서 한 칸씩 밀린다
			}
			if (r == 0) {
				// 승자가 없으면 1위 강조를 하지 않는다 (나간 사람이 우승자처럼 보이지 않게)
				for (int c = 0; c < COL_X.length; c++) {
					if (!winner.equals(Protocol.EMPTY)) {
						lblRows[r][c].setFont(FONT_HEAD);
						lblRows[r][c].setForeground(COLOR_FIRST);
					} else { // 전에 강조한 것이 남지 않게 다른 줄과 같은 값으로 되돌린다
						lblRows[r][c].setFont(rowFont[c]);
						lblRows[r][c].setForeground(rowColor[c]);
					}
				}
			}
		}
	}
}
