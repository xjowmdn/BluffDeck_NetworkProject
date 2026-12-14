package client;

import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.Icon;
import javax.swing.JTextField;
import javax.swing.JTextPane;
import javax.swing.KeyStroke;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

import common.Protocol;

// 채팅·이모티콘 패널 (F10). 대기실과 게임 화면에 같은 패널을 하나씩 붙여 쓴다.
// 보낸 채팅은 바로 화면에 쓰지 않고, 서버가 방 전체에 돌려준 CHAT_MSG를 받아서 쓴다 (수업 실습 자료 14의 채팅과 같은 방식).
public class ChatPanel extends JPanel {

	private static final long serialVersionUID = 1L;
	// 이모티콘 번호 = 배열 위치. 서버에는 번호만 보낸다 (계획서 6장 F10). 개수는 Protocol.EMOJI_COUNT와 같아야 한다
	public static final String[] EMOJI_NAMES = { "ㅋㅋ", "헉!", "의심", "ㅠㅠ", "믿어", "굿" };

	private NetworkClient network;
	private JTextPane textPane; // 글자만 되는 JTextArea와 달리 이모티콘 그림도 줄 안에 넣을 수 있다 (임동욱 수정)
	private JTextField txtInput;
	private JButton btnSend;
	private JButton btnTalk; // 누르고 있는 동안 말하기 (F15)
	private JButton[] btnEmoji = new JButton[EMOJI_NAMES.length];

	// width, height: 이 패널의 크기. 안의 칸은 크기에 맞춰 배치한다
	public ChatPanel(NetworkClient network, int width, int height) {
		this.network = network;
		setLayout(null);
		setBorder(BorderFactory.createTitledBorder("채팅"));
		setSize(width, height);

		textPane = new JTextPane(); // 긴 채팅은 가로 스크롤 대신 알아서 줄을 바꾼다
		textPane.setEditable(false);
		JScrollPane scrollPane = new JScrollPane(textPane);
		scrollPane.setBounds(8, 18, width - 16, height - 92);
		add(scrollPane);

		Myaction action = new Myaction();
		int emojiW = (width - 16) / EMOJI_NAMES.length;
		for (int i = 0; i < EMOJI_NAMES.length; i++) {
			btnEmoji[i] = new JButton(Res.emoji(i)); // 도트 이모티콘 그림
			btnEmoji[i].setToolTipText(EMOJI_NAMES[i]);
			btnEmoji[i].setMargin(new Insets(0, 0, 0, 0)); // 버튼이 좁아서 그림 둘레 여백을 없앤다
			btnEmoji[i].setBounds(8 + i * emojiW, height - 70, emojiW - 2, 34);
			btnEmoji[i].addActionListener(action);
			add(btnEmoji[i]);
		}

		txtInput = new JTextField();
		txtInput.setBounds(8, height - 32, width - 134, 24);
		txtInput.addActionListener(action); // 엔터를 눌러도 보낸다
		add(txtInput);

		btnSend = new JButton("전송");
		btnSend.setMargin(new Insets(0, 0, 0, 0));
		btnSend.setBounds(width - 122, height - 32, 52, 24);
		btnSend.addActionListener(action);
		add(btnSend);

		btnTalk = new JButton("말하기");
		btnTalk.setToolTipText("누르고 있는 동안 말하기 (T 키, 채팅 칸에서는 F1 키)");
		btnTalk.setMargin(new Insets(0, 0, 0, 0));
		btnTalk.setBounds(width - 66, height - 32, 58, 24);
		btnTalk.addMouseListener(new TalkAction());
		add(btnTalk);

		// T 키를 누르고 있는 동안에도 말한다 (임동욱 추가). 채팅 칸에 글을 쓰는 중에는 T가 글자로 들어가야 하므로
		// 그때는 T를 무시하고(TalkKey 참고), 글자가 입력되지 않는 F1 키로 말한다.
		// KeyListener는 커서가 있는 부품에만 오므로, 창 안 어디에 커서가 있어도 받도록 WHEN_IN_FOCUSED_WINDOW에 등록한다
		getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_T, 0, false), "talkStart");
		getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_T, 0, true), "talkStop");
		getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_F1, 0, false), "talkStartAnywhere");
		getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_F1, 0, true), "talkStop");
		getActionMap().put("talkStart", new TalkKey(true, false));
		getActionMap().put("talkStartAnywhere", new TalkKey(true, true));
		getActionMap().put("talkStop", new TalkKey(false, true));
	}

	// 키를 누르고 있으면 Windows가 누름 이벤트를 계속 다시 보낸다.
	// 그때마다 startTalk를 부르면 마이크를 껐다 켜므로, 처음 누를 때 한 번만 시작하고 뗄 때 끝낸다
	private boolean keyDown = false; // 화면 스레드만 쓴다

	class TalkKey extends AbstractAction {
		private static final long serialVersionUID = 1L;
		private boolean start; // true면 누름, false면 뗌
		private boolean inChat; // 채팅 칸에 커서가 있어도 받을지 (F1은 받고 T는 안 받는다)

		TalkKey(boolean start, boolean inChat) {
			this.start = start;
			this.inChat = inChat;
		}

		@Override
		public void actionPerformed(ActionEvent e) {
			if (start) {
				if (inChat == false && txtInput.isFocusOwner()) // 채팅을 치는 중이면 T는 글자로만 쓴다
					return;
				if (keyDown) // 반복해서 온 누름은 무시한다
					return;
				keyDown = true;
				network.startTalk();
			} else {
				if (keyDown == false) // 채팅 칸에서 친 T를 뗀 것이면 말하기와 상관없다
					return;
				keyDown = false;
				network.stopTalk();
			}
		}
	}

	class Myaction implements ActionListener {
		@Override
		public void actionPerformed(ActionEvent e) {
			if (e.getSource() == btnSend || e.getSource() == txtInput) {
				String text = txtInput.getText().trim();
				if (text.length() == 0)
					return;
				network.send(Protocol.CHAT + Protocol.SEP + text); // 글자 수와 내용 검사는 서버가 한다
				txtInput.setText("");
				return;
			}
			for (int i = 0; i < btnEmoji.length; i++) {
				if (e.getSource() == btnEmoji[i])
					network.send(Protocol.EMOJI + Protocol.SEP + i);
			}
		}
	}

	// 누를 때 말하기를 시작하고 뗄 때 끝낸다 (ActionListener는 뗐을 때 한 번만 불려서 쓸 수 없다)
	class TalkAction extends MouseAdapter {
		@Override
		public void mousePressed(MouseEvent e) {
			network.startTalk();
		}

		@Override
		public void mouseReleased(MouseEvent e) {
			network.stopTalk();
		}
	}

	// 마이크가 켜져 있는 동안 버튼을 붉게 한다
	public void setTalk(boolean on) {
		if (on)
			btnTalk.setBackground(Res.RED);
		else
			btnTalk.setBackground(Res.WOOD_MID);
	}

	// 나에게만 보이는 안내 한 줄
	public void addInfo(String text) {
		append("(" + text + ")", null);
	}

	// CHAT_MSG|닉네임|내용
	public void addChat(String name, String text) {
		append(name + " : " + text, null);
	}

	// EMOJI_MSG|닉네임|번호. 모르는 번호면 무시한다
	public void addEmoji(String name, String no) {
		int idx;
		try {
			idx = Integer.parseInt(no);
		} catch (NumberFormatException e) {
			return;
		}
		if (idx < 0 || idx >= EMOJI_NAMES.length)
			return;
		append(name + " : ", Res.emoji(idx)); // 글자 대신 도트 이모티콘 그림을 보여 준다
	}

	// 한 줄 추가하고 맨 아래가 보이게 한다
	// icon이 있으면 글자 뒤에 그림을 붙인다. 그림은 글자 한 칸 자리에 '그림' 속성을 달아서 넣는다
	private void append(String text, Icon icon) {
		StyledDocument doc = textPane.getStyledDocument();
		try {
			doc.insertString(doc.getLength(), text, null);
			if (icon != null) {
				// 그림을 라벨에 담아 넣는다. 그냥 넣으면 그림 아래 끝에 글자가 붙으므로 그림을 조금 내려 글자와 가운데를 맞춘다
				JLabel lbl = new JLabel(icon);
				lbl.setAlignmentY(0.7f);
				SimpleAttributeSet attr = new SimpleAttributeSet();
				StyleConstants.setComponent(attr, lbl);
				doc.insertString(doc.getLength(), " ", attr);
			}
			doc.insertString(doc.getLength(), "\n", null);
		} catch (BadLocationException e) {
			// 항상 문서 맨 끝에 넣으므로 일어나지 않는다
		}
		textPane.setCaretPosition(doc.getLength());
	}
}
