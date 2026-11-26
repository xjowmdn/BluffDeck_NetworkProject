package client;

import java.awt.Font;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;

import common.Protocol;

// 게임 화면의 배신자 모드 칸 (F09): 내 역할 표시와 고발
// 역할(ROLE)은 본인에게만 온다. 고발할 수 있는지는 서버가 다시 검사한다.
public class TraitorPanel extends JPanel {

	private static final long serialVersionUID = 1L;
	private static final Font FONT_SMALL = new Font("Dialog", Font.PLAIN, 12);

	private GameView game; // 고발 요청은 턴 번호를 가진 게임 화면을 거쳐 보낸다
	private String userName;
	private JLabel lblRole;
	private JComboBox<String> cbTarget; // 고발할 사람 (나를 뺀 살아 있는 사람)
	private JButton btnAccuse;

	private boolean traitorMode = false; // ROLE을 받았으면 배신자 모드 게임
	private boolean accused = false; // 이번 게임에 고발을 했는지 (게임당 1회)
	private boolean turnOn = false; // 지금 게임 화면의 버튼이 켜져 있는지 (내 턴)

	// names: GAME_STARTED의 닉네임들
	public TraitorPanel(GameView game, String userName, String[] names) {
		this.game = game;
		this.userName = userName;
		setLayout(null);
		setBorder(BorderFactory.createTitledBorder("배신자"));

		lblRole = new JLabel("배신자 모드 아님");
		lblRole.setFont(FONT_SMALL);
		lblRole.setBounds(8, 18, 105, 24);
		add(lblRole);

		cbTarget = new JComboBox<String>();
		for (int i = 0; i < names.length; i++) {
			if (!names[i].equals(userName))
				cbTarget.addItem(names[i]);
		}
		cbTarget.setFont(FONT_SMALL);
		cbTarget.setBounds(113, 18, 66, 24);
		add(cbTarget);

		btnAccuse = new JButton("고발");
		btnAccuse.setFont(FONT_SMALL);
		btnAccuse.setMargin(new Insets(0, 0, 0, 0));
		btnAccuse.setBounds(181, 18, 46, 24);
		btnAccuse.addActionListener(new Myaction());
		add(btnAccuse);

		// 배신자 모드 게임이 아니면 고발 칸은 보이지 않는다
		cbTarget.setVisible(false);
		btnAccuse.setVisible(false);
	}

	class Myaction implements ActionListener {
		@Override
		public void actionPerformed(ActionEvent e) {
			String target = (String) cbTarget.getSelectedItem();
			if (target == null)
				return;
			String no = game.getTurnNo(); // 확인 창을 띄우기 전의 턴 번호를 기억해 둔다
			// 틀리면 내가 룰렛을 당기므로 잘못 누르지 않게 한 번 더 묻는다
			int answer = JOptionPane.showConfirmDialog(game, target + "님을 배신자로 고발할까요?\n틀리면 내가 룰렛을 당깁니다.",
					"고발", JOptionPane.YES_NO_OPTION);
			if (answer == JOptionPane.YES_OPTION)
				game.accuse(target, no);
		}
	}

	// 게임 화면의 버튼이 켜지고 꺼질 때 같이 부른다
	public void setButton(boolean on) {
		turnOn = on;
		btnAccuse.setEnabled(on && traitorMode && accused == false && cbTarget.getItemCount() > 0);
	}

	// 탈락하거나 나간 사람은 고발할 수 없다
	public void removeTarget(String name) {
		cbTarget.removeItem(name);
		setButton(turnOn);
	}

	// ROLE, ACCUSE_RESULT 처리. 라운드 기록에 남길 문장을 돌려준다 (없으면 null)
	public String receive(String[] args) {
		if (args[0].equals(Protocol.ROLE) && args.length >= 3) { // ROLE|역할|목표
			traitorMode = true;
			cbTarget.setVisible(true);
			btnAccuse.setVisible(true);
			if (args[1].equals(Protocol.TRAITOR)) {
				lblRole.setText("배신자 → " + args[2]);
				lblRole.setToolTipText("목표 " + args[2] + "님이 먼저 탈락하면 내가 이깁니다");
			} else {
				lblRole.setText("일반");
				lblRole.setToolTipText("배신자를 찾아 고발하세요 (게임당 1회)");
			}
			setButton(turnOn);
			return null; // ROUND_START보다 먼저 와서 기록에 넣어도 바로 지워지므로 넣지 않는다. 역할은 이 칸에 보인다
		}
		if (args[0].equals(Protocol.ACCUSE_RESULT) && args.length >= 4) { // ACCUSE_RESULT|고발자|대상|결과
			if (args[1].equals(userName))
				accused = true;
			if (args[3].equals(Protocol.SUCCESS)) {
				if (args[2].equals(userName))
					lblRole.setText("배신자 (들킴)");
				return args[1] + " 고발 성공: " + args[2] + " = 배신자";
			}
			return args[1] + " 고발 실패 (" + args[2] + ")"; // 진짜 배신자는 알려 주지 않는다
		}
		return null;
	}
}
