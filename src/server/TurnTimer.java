package server;

// 턴 하나의 제한시간을 세는 스레드 (rules.md 2.7)
// 턴이 시작될 때 새로 만들어 start() 하고, 턴이 끝나면 stopTimer()로 멈춘다.
// 턴마다 새 객체를 만든다 (스레드는 한 번 끝나면 다시 start 할 수 없음).
public class TurnTimer extends Thread {

	public static final int TURN_SECONDS = 20; // 턴 제한시간 (rules.md 1장)

	private int turnNo; // 이 타이머가 세고 있는 턴 번호
	private int remain = TURN_SECONDS; // 남은 시간(초)
	// stopTimer()는 다른 스레드가 부르고 run()이 읽으므로 volatile로 바뀐 값이 바로 보이게 한다 (강의자료 07)
	private volatile boolean stopped = false;

	public TurnTimer(int turnNo) {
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

	// 매초 남은 시간을 알림
	private void tick() {
		// TODO Room ↔ GameEngine 연결이 정해지면 방 전체에 TIMER|남은초 전송으로 바꿈
		System.out.println("[타이머] 턴 " + turnNo + " 남은 시간 " + remain);
	}

	// 시간 초과를 알림
	private void timeout() {
		// TODO Room ↔ GameEngine 연결이 정해지면 GameEngine에 턴 번호와 함께 시간 초과를 알림
		// (GameEngine이 현재 턴 번호와 같을 때만 TIMEOUT 전송과 대신 내기를 처리)
		System.out.println("[타이머] 턴 " + turnNo + " 시간 초과");
	}
}
