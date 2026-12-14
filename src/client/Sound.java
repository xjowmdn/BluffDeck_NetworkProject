package client;

import java.io.File;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.LineEvent;
import javax.sound.sampled.LineListener;

// 효과음 (F14). 계획서 10장의 javax.sound.sampled를 쓴다.
// sounds 폴더의 "이름.wav"를 한 번 재생한다. 소리는 모두 직접 만든 8비트 효과음이다.
public class Sound {

	// false면 소리를 내지 않는다. 바꾸는 곳은 효과음 체크박스(Res.makeSoundCheck) 한 곳뿐이라 setOn으로만 바꾼다.
	// 연출 스레드에서도 play를 부르므로 volatile (강의자료 07)
	private static volatile boolean on = true;

	public static void setOn(boolean value) {
		on = value;
	}

	// 소리가 겹쳐도 되도록 재생할 때마다 새 Clip을 연다. 다 재생하면 닫아서 자원을 돌려준다
	public static void play(String name) {
		if (on == false)
			return;
		try {
			AudioInputStream ais = AudioSystem.getAudioInputStream(new File("sounds/" + name + ".wav"));
			final Clip clip = AudioSystem.getClip();
			clip.open(ais);
			clip.addLineListener(new LineListener() {
				public void update(LineEvent e) {
					if (e.getType() == LineEvent.Type.STOP)
						clip.close();
				}
			});
			clip.start(); // 바로 돌아오고 소리는 따로 재생된다
		} catch (Exception e) {
			// 소리 장치가 없거나 파일이 없어도 게임은 계속한다
			System.out.println("효과음 재생 실패: " + name);
		}
	}

	// ---------- 배경음악 ----------
	// 화면마다 다른 곡(sounds/bgm_이름.wav)을 끝없이 반복한다. 효과음과 따로 켜고 끈다(Res.makeBgmCheck).
	// 접속 title, 로비 lobby, 대기실 room, 게임 game, 결과 win/lose. 승패 효과음(win/lose.wav)은 결과 곡 위에 겹쳐 짧게 울린다.
	// 아래 메서드들은 모두 화면 스레드에서 부르지만, 같은 Clip을 두 번 열지 않도록 synchronized로 막아 둔다
	private static boolean bgmOn = true;
	private static String bgmName = null; // 지금 화면의 곡 이름. 꺼 두어도 기억해서 다시 켜면 이 곡을 튼다
	private static Clip bgm = null; // 재생 중이 아니면 null

	// 화면이 바뀔 때 부른다. 같은 곡이 이미 나오고 있으면 끊지 않고 그대로 둔다
	public static synchronized void playBgm(String name) {
		if (name.equals(bgmName) && bgm != null)
			return;
		stopBgm();
		bgmName = name;
		if (bgmOn == false)
			return;
		try {
			AudioInputStream ais = AudioSystem.getAudioInputStream(new File("sounds/bgm_" + name + ".wav"));
			bgm = AudioSystem.getClip();
			bgm.open(ais);
			bgm.loop(Clip.LOOP_CONTINUOUSLY);
		} catch (Exception e) {
			stopBgm(); // 열다 실패한 Clip은 닫는다. 배경음악 없이 게임은 계속한다
			System.out.println("배경음악 재생 실패: " + name);
		}
	}

	private static synchronized void stopBgm() {
		if (bgm != null) {
			bgm.close();
			bgm = null;
		}
	}

	// 체크박스를 끄면 멈추고, 다시 켜면 지금 화면의 곡을 처음부터 튼다
	public static synchronized void setBgmOn(boolean value) {
		bgmOn = value;
		if (value && bgmName != null)
			playBgm(bgmName);
		else
			stopBgm();
	}
}
