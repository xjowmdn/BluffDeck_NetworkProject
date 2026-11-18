package server;

// 턴 하나의 제한시간을 세는 스레드 (rules.md 2.7)
// 턴이 시작될 때 새로 만들어 start() 하고, 턴이 끝나면 stopTimer()로 멈춘다.
// 턴마다 새 객체를 만든다 (스레드는 한 번 끝나면 다시 start 할 수 없음).
// 이 스레드는 Room 잠금 밖에서 돌고, 알릴 때만 Room의 메서드를 불러 잠금 안에서 GameEngine이 처리하게 한다.
public class TurnTimer extends Thread {

	public static final int TURN_SECONDS = 20; // 턴 제한시간 (rules.md 1장)

	private Room room; // 남은 시간과 시간 초과를 알릴 방
	private int turnNo; // 이 타이머가 세고 있는 턴 번호
	private int remain = TURN_SECONDS; // 남은 시간(초)
	// stopTimer()는 다른 스레드가 부르고 run()이 읽으므로 volatile로 바뀐 값이 바로 보이게 한다 (강의자료 07)
	private volatile boolean stopped = false;

	public TurnTimer(Room room, int turnNo) {
		this.room = room;
		this.turnNo = turnNo;
	}

	public void run() {
		tick(); // 턴이 시작되자마자 20을 먼저 알림
		while (remain > 0) {
			try {
				Thread.sleep(1000); // 1초 기다림
			} catch (InterruptedException e) {
				return;
			}
			if (stopped) // 기다리는 동안 턴이 끝났으면 아무것도 하지 않고 끝냄
				return;
			remain--;
			tick();
		}
		timeout(); // 남은 시간이 0이 됨
	}

	// 턴이 끝났을 때 부른다. 다음 1초가 지나면 스레드가 스스로 끝난다.
	public void stopTimer() {
		stopped = true;
	}

	// 매초 남은 시간을 알림. 턴 번호를 같이 넘겨서 이미 끝난 턴의 타이머면 GameEngine이 무시한다.
	private void tick() {
		room.timerTick(turnNo, remain);
	}

	// 시간 초과를 알림. GameEngine이 현재 턴 번호와 같을 때만 TIMEOUT 전송과 대신 내기를 처리한다.
	private void timeout() {
		room.timerTimeout(turnNo);
	}
}
