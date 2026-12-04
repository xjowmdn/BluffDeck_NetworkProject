package client;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketTimeoutException;
import java.util.Vector;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.TargetDataLine;

import common.Protocol;

// UDP 음성채팅 (F15, protocol.md 12장). 말하기 버튼을 누르고 있는 동안만 마이크를 켜서 보낸다.
// 스레드 3개: 주소를 알리는 HelloThread, 음성을 받아 재생하는 ListenVoice, 말하는 동안만 있는 MicThread
// 손 움직임(F16)도 같은 소켓으로 보내고 받는다. 다시 보내는 HoverThread를 하나 더 둔다 (송민근 추가)
public class VoiceClient {

	// 8000Hz 16비트 모노 (전화 정도의 음질). 1초에 16000바이트라서 640바이트가 0.04초 분량이다
	private static final AudioFormat FORMAT = new AudioFormat(8000f, 16, 1, true, false);
	private static final int HELLO_MS = 5000; // 주소를 다시 알리는 간격
	private static final int TALK_OFF_MS = 300; // 이만큼 음성이 안 오면 말이 끝난 것으로 본다
	private static final int CHECK_MS = 100; // 음성이 안 올 때도 이 간격으로 말이 끝났는지 확인한다
	private static final int HOVER_RESEND_MS = 200; // 같은 칸에 있는 동안 손 움직임을 다시 보내는 간격 (F16, 송민근 추가)
	private static final int HOVER_OFF_MS = 600; // 이만큼 손 움직임이 안 오면 표시를 끈다 (송민근 추가)

	// 음성 듣기 (Res.makeVoiceCheck). 화면 스레드가 바꾸고 ListenVoice가 읽으므로 volatile (강의자료 07)
	// 여러 곳에서 직접 바꾸지 못하게 private으로 두고 setListen으로만 바꾼다
	private static volatile boolean listen = true;

	public static void setListen(boolean value) {
		listen = value;
	}

	private NetworkClient network; // 말하는 사람을 화면에 알릴 곳
	private InetAddress serverAddress;
	private int serverPort;
	private int key; // 서버가 준 내 번호
	private DatagramSocket socket;
	private MicThread mic = null;
	// 지금 마우스를 올린 손패 칸. 화면 스레드가 바꾸고 HoverThread가 읽으므로 volatile (송민근 추가)
	private volatile int hoverCell = Protocol.HOVER_NONE;

	public VoiceClient(NetworkClient network, InetAddress serverAddress, int serverPort, int key) throws IOException {
		this.network = network;
		this.serverAddress = serverAddress;
		this.serverPort = serverPort;
		this.key = key;
		socket = new DatagramSocket(); // 포트 번호를 안 주면 비어 있는 포트를 쓴다
		socket.setSoTimeout(CHECK_MS); // receive가 이 시간마다 깨어나게 한다
		new HelloThread().start();
		new ListenVoice().start();
		new HoverThread().start(); // (송민근 추가)
	}

	// 소켓을 닫으면 기다리던 receive에서 예외가 나고 스레드들이 끝난다
	public void close() {
		stopTalk();
		socket.close();
	}

	// ---------- 말하기 ----------

	public synchronized void startTalk() {
		stopTalk();
		mic = new MicThread(mic);
		mic.start();
	}

	public synchronized void stopTalk() {
		if (mic != null)
			mic.stop = true;
	}

	// 종류 + 번호 + 소리. HELLO는 소리가 0바이트이다. 손 움직임은 소리 자리에 칸 1바이트를 넣는다 (송민근 추가)
	private void sendPacket(int type, byte[] sound, int length) throws IOException {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		DataOutputStream out = new DataOutputStream(bytes);
		out.writeByte(type);
		out.writeInt(key);
		out.write(sound, 0, length);
		byte[] data = bytes.toByteArray();
		socket.send(new DatagramPacket(data, data.length, serverAddress, serverPort));
	}

	// 서버에 내 UDP 주소를 알리는 스레드. 패킷이 빠질 수 있어서 계속 다시 보낸다
	class HelloThread extends Thread {
		public void run() {
			while (socket.isClosed() == false) {
				try {
					sendPacket(Protocol.UDP_HELLO, new byte[0], 0);
				} catch (IOException e) {
					// 못 보냈으면 다음 차례에 다시 보낸다
				}
				try {
					Thread.sleep(HELLO_MS);
				} catch (InterruptedException e) {
					return;
				}
			}
		}
	}

	// ---------- 손 움직임 보내기 (F16, 송민근 추가) ----------

	// 손패 칸에 마우스를 올리거나 뗐다. 칸이 바뀔 때만 바로 보낸다 (마우스가 움직일 때마다 보내지 않는다)
	// HoverThread와 동시에 보내면 순서가 바뀔 수 있어서 synchronized
	public synchronized void setHover(int cell) {
		if (cell == hoverCell)
			return;
		hoverCell = cell;
		sendHover(cell);
	}

	// 같은 칸에 있는 동안 다시 보낸다. 치움(HOVER_NONE)은 다시 보내지 않는다
	private synchronized void resendHover() {
		if (hoverCell != Protocol.HOVER_NONE)
			sendHover(hoverCell);
	}

	private void sendHover(int cell) {
		byte[] data = { (byte) cell }; // 255도 1바이트에 들어간다 (서버는 readUnsignedByte로 읽는다)
		try {
			sendPacket(Protocol.UDP_HOVER, data, 1);
		} catch (IOException e) {
			// UDP라 빠져도 되고, 같은 칸이면 0.2초 뒤에 다시 보낸다
		}
	}

	// 같은 칸에 있는 동안 0.2초마다 다시 보내는 스레드. UDP는 빠질 수 있어서 HelloThread처럼 계속 보낸다
	class HoverThread extends Thread {
		public void run() {
			while (socket.isClosed() == false) {
				resendHover();
				try {
					Thread.sleep(HOVER_RESEND_MS);
				} catch (InterruptedException e) {
					return;
				}
			}
		}
	}

	// 말하는 동안만 살아 있는 스레드: 마이크에서 0.04초씩 읽어서 보낸다
	class MicThread extends Thread {
		private MicThread before; // 바로 전에 말하던 스레드
		// 버튼을 뗀 화면 스레드가 바꾸고 이 스레드가 읽으므로 volatile.
		// 스레드마다 따로 두어서, 빠르게 떼었다 다시 눌러도 전 스레드가 되살아나지 않는다
		volatile boolean stop = false;

		MicThread(MicThread before) {
			this.before = before;
		}

		public void run() {
			TargetDataLine line = null;
			try {
				if (before != null)
					before.join(); // 전 스레드가 마이크를 닫을 때까지 기다린다
				before = null;
				if (stop) // 기다리는 동안 버튼을 뗐으면 마이크를 켜지 않는다
					return;
				line = AudioSystem.getTargetDataLine(FORMAT);
				line.open(FORMAT, Protocol.VOICE_BYTES * 4);
				line.start();
				network.talkChanged(null, true); // null이면 나
				byte[] buffer = new byte[Protocol.VOICE_BYTES];
				while (stop == false && socket.isClosed() == false) {
					int n = line.read(buffer, 0, buffer.length); // 0.04초 분량이 찰 때까지 기다린다
					if (n > 0)
						sendPacket(Protocol.UDP_VOICE, buffer, n);
				}
			} catch (InterruptedException e) {
				// 전 스레드를 기다리다 끊긴 경우. 마이크를 열지 않고 끝낸다
			} catch (IOException e) {
				if (socket.isClosed() == false)
					network.voiceError("음성을 보내지 못했습니다");
			} catch (Exception e) {
				// 마이크가 없으면 IllegalArgumentException, 다른 프로그램이 쓰고 있으면 LineUnavailableException
				network.voiceError("마이크를 쓸 수 없습니다");
			} finally {
				if (line != null)
					line.close();
				network.talkChanged(null, false);
			}
		}
	}

	// ---------- 듣기 ----------

	// 말하는 사람 한 명. 두 사람이 같이 말해도 소리가 이어지도록 재생 줄(line)을 사람마다 따로 둔다
	// ListenVoice 스레드만 쓴다
	class Speaker {
		String name;
		SourceDataLine line = null;
		long lastTime; // 마지막으로 음성이 온 시각
		boolean talking = false;

		Speaker(String name) {
			this.name = name;
		}

		void play(byte[] sound) {
			try {
				if (line == null) {
					SourceDataLine newLine = AudioSystem.getSourceDataLine(FORMAT);
					newLine.open(FORMAT, Protocol.VOICE_BYTES * 8); // 최대 0.32초까지 모아 둔다
					newLine.start();
					line = newLine; // 여는 데 성공했을 때만 쓴다
				}
				// 재생할 것이 없을 때(말을 시작할 때, 패킷이 늦어 끊겼을 때)는 빈 소리를 0.16초 먼저 넣는다.
				// 마이크가 0.1초 분량을 몰아서 주기도 해서, 이만큼 여유가 있어야 다음 패킷이 늦어도 끊기지 않는다
				if (line.available() >= line.getBufferSize())
					write(new byte[Protocol.VOICE_BYTES * 4]);
				write(sound);
			} catch (Exception e) {
				// 스피커가 없어도 누가 말하는지 표시는 한다
			}
		}

		// 빈자리가 모자라면 버린다. write는 자리가 날 때까지 기다리므로 그대로 쓰면 다른 사람의 음성까지 늦어진다
		private void write(byte[] data) {
			if (line.available() >= data.length)
				line.write(data, 0, data.length);
		}
	}

	// 손 움직임을 보낸 사람 한 명 (F16, 송민근 추가). ListenVoice 스레드만 쓴다
	class Hover {
		String name;
		int cell = Protocol.HOVER_NONE; // 화면에 알린 칸
		long lastTime; // 마지막으로 손 움직임이 온 시각

		Hover(String name) {
			this.name = name;
		}
	}

	// 서버가 전해 준 음성과 손 움직임을 받는 스레드
	class ListenVoice extends Thread {
		private Vector<Speaker> speakers = new Vector<Speaker>();
		private Vector<Hover> hovers = new Vector<Hover>(); // (송민근 추가)

		public void run() {
			byte[] buffer = new byte[1024];
			while (socket.isClosed() == false) {
				try {
					DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
					socket.receive(packet);
					// 서버가 아닌 곳에서 온 패킷은 버린다
					if (packet.getAddress().equals(serverAddress) && packet.getPort() == serverPort)
						handle(packet);
				} catch (SocketTimeoutException e) {
					// 음성이 없을 때. 아래에서 말이 끝난 사람만 확인한다
				} catch (IOException e) {
					// 소켓이 닫혔으면 while 조건에서 끝난다. 잘못된 패킷이면 다음 것을 기다린다
				}
				checkTalkEnd();
				checkHoverEnd(); // (송민근 추가)
			}
			for (int i = 0; i < speakers.size(); i++) {
				if (speakers.get(i).line != null)
					speakers.get(i).line.close();
			}
		}

		// 종류 + 닉네임 + 소리 (손 움직임은 소리 대신 칸 1바이트)
		private void handle(DatagramPacket packet) throws IOException {
			DataInputStream in = new DataInputStream(
					new ByteArrayInputStream(packet.getData(), packet.getOffset(), packet.getLength()));
			int type = in.readByte();
			if (type == Protocol.UDP_HOVER) { // (송민근 추가)
				String hoverName = in.readUTF();
				handleHover(hoverName, in.readUnsignedByte());
				return;
			}
			if (type != Protocol.UDP_VOICE)
				return;
			String name = in.readUTF();
			byte[] sound = new byte[in.available()];
			in.readFully(sound);

			Speaker speaker = findSpeaker(name);
			if (listen)
				speaker.play(sound);
			speaker.lastTime = System.currentTimeMillis();
			if (speaker.talking == false) { // 패킷마다 화면을 바꾸지 않고 말을 시작할 때만 알린다
				speaker.talking = true;
				network.talkChanged(name, true);
			}
		}

		// 손 움직임 하나 (송민근 추가). 같은 칸이 계속 오면 시각만 바꾸고 화면은 칸이 바뀔 때만 알린다
		private void handleHover(String name, int cell) {
			Hover hover = findHover(name);
			hover.lastTime = System.currentTimeMillis();
			if (hover.cell != cell) {
				hover.cell = cell;
				network.hoverChanged(name, cell);
			}
		}

		// 처음 손 움직임을 보낸 사람이면 새로 만든다 (송민근 추가)
		private Hover findHover(String name) {
			for (int i = 0; i < hovers.size(); i++) {
				if (hovers.get(i).name.equals(name))
					return hovers.get(i);
			}
			Hover hover = new Hover(name);
			hovers.add(hover);
			return hover;
		}

		// 0.6초 동안 손 움직임이 안 온 사람은 표시를 끈다. 치움 패킷이 빠졌거나 그 사람이 나간 경우 (송민근 추가)
		private void checkHoverEnd() {
			long now = System.currentTimeMillis();
			for (int i = 0; i < hovers.size(); i++) {
				Hover hover = hovers.get(i);
				if (hover.cell != Protocol.HOVER_NONE && now - hover.lastTime > HOVER_OFF_MS) {
					hover.cell = Protocol.HOVER_NONE;
					network.hoverChanged(hover.name, Protocol.HOVER_NONE);
				}
			}
		}

		// 처음 말하는 사람이면 새로 만든다
		private Speaker findSpeaker(String name) {
			for (int i = 0; i < speakers.size(); i++) {
				if (speakers.get(i).name.equals(name))
					return speakers.get(i);
			}
			Speaker speaker = new Speaker(name);
			speakers.add(speaker);
			return speaker;
		}

		private void checkTalkEnd() {
			long now = System.currentTimeMillis();
			for (int i = 0; i < speakers.size(); i++) {
				Speaker speaker = speakers.get(i);
				if (speaker.talking && now - speaker.lastTime > TALK_OFF_MS) {
					speaker.talking = false;
					network.talkChanged(speaker.name, false);
				}
			}
		}
	}
}
