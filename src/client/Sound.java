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
	// 효과음과 따로 켜고 끈다(Res.makeBgmCheck). Clip 하나를 끝없이 반복 재생한다.
	// 아래 메서드들은 모두 화면 스레드에서만 부르지만, 같은 Clip을 두 번 열지 않도록 synchronized로 막아 둔다
	private static boolean bgmOn = true;
	private static Clip bgm = null; // 재생 중이 아니면 null

	// 대기실 화면을 만들 때마다 부른다. 이미 재생 중이거나 꺼 두었으면 아무것도 하지 않는다
	public static synchronized void startBgm() {
		if (bgmOn == false || bgm != null)
			return;
		try {
			AudioInputStream ais = AudioSystem.getAudioInputStream(new File("sounds/bgm.wav"));
			bgm = AudioSystem.getClip();
			bgm.open(ais);
			bgm.loop(Clip.LOOP_CONTINUOUSLY);
		} catch (Exception e) {
			stopBgm(); // 열다 실패한 Clip은 닫는다. 배경음악 없이 게임은 계속한다
			System.out.println("배경음악 재생 실패");
		}
	}

	private static synchronized void stopBgm() {
		if (bgm != null) {
			bgm.close();
			bgm = null;
		}
	}

	// 체크박스를 끄면 멈추고, 다시 켜면 처음부터 재생한다
	public static synchronized void setBgmOn(boolean value) {
		bgmOn = value;
		if (value)
			startBgm();
		else
			stopBgm();
	}
}
