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

	private static final Color COLOR_BACK = new Color(245, 240, 228);
	private static final Color COLOR_LINE = new Color(150, 140, 120);
	private static final Color COLOR_FIRST = new Color(30, 130, 60); // 1위 글자색
	private static final Font FONT_WINNER = new Font("Dialog", Font.BOLD, 26);
	private static final Font FONT_REASON = new Font("Dialog", Font.BOLD, 18);
	private static final Font FONT_HEAD = new Font("Dialog", Font.BOLD, 13);
	private static final Font FONT_ROW = new Font("Dialog", Font.PLAIN, 13);

	private GameView gameView; // 버튼을 누르면 화면을 바꿔 줄 곳
	private JLabel lblWinner;
	private JLabel lblReason; // 사유와 배신자
	private JLabel[][] lblRows = new JLabel[MAX_ROW][COL_X.length];
	private JButton btnRoom;
	private JButton btnLeave;

	public ResultView(GameView gameView) {
		this.gameView = gameView;
		setLayout(null);
		setBackground(COLOR_BACK);
		setBorder(BorderFactory.createLineBorder(COLOR_LINE));

		lblWinner = new JLabel("");
		lblWinner.setFont(FONT_WINNER);
		lblWinner.setHorizontalAlignment(SwingConstants.CENTER);
		lblWinner.setBounds(10, 18, 650, 38);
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
		if (reason.equals(Protocol.WIN_LAST))
			text = "마지막 생존";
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
				for (int c = 0; c < COL_X.length; c++) {
					lblRows[r][c].setFont(FONT_HEAD);
					lblRows[r][c].setForeground(COLOR_FIRST);
				}
			}
		}
	}
}
