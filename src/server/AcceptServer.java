package server;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

// 새 클라이언트의 접속을 계속 받아 주는 스레드
// 서버가 켜져 있는 동안 한 번 만들어서 계속 사용한다.
public class AcceptServer extends Thread {

	private BluffServer server; // 로그창에 출력하기 위해 서버 화면 객체를 받아 둔다
	private ServerSocket serverSocket; // BluffServer에서 만든 서버소켓

	public AcceptServer(BluffServer server, ServerSocket serverSocket) {
		this.server = server;
		this.serverSocket = serverSocket;
	}

	public void run() {
		while (true) { // 접속을 계속 받기 위해 무한 반복
			try {
				server.AppendText("Waiting clients ...");
				Socket clientSocket = serverSocket.accept(); // 접속이 올 때까지 여기서 멈춰서 기다린다
				server.AppendText("새 접속: " + clientSocket.getInetAddress().getHostAddress()
						+ ":" + clientSocket.getPort());
				// 다음 단계에서 이 소켓으로 UserService 스레드를 만들어 사용자를 관리한다.
			} catch (IOException e) {
				server.AppendText("accept 에러: " + e.getMessage());
			}
		}
	}
}
