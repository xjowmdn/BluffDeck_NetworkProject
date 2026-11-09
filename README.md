# 블러프 덱 (Bluff Deck)

2~4명이 한 방에 모여 카드를 뒷면으로 내며 거짓말하고, 서로 의심하고, 들킨 사람이 러시안룰렛을 당기는 Java 소켓 기반 온라인 멀티플레이 카드 게임입니다.

- 과목: 네트워크프로그래밍 (신성 교수님)
- 팀: 8번 포트 — 임동욱(2271361, A), 송민근(2271376, B)
- 개발 환경: Java (JDK 21), Eclipse + WindowBuilder, Swing, `java.net`
- 외부 라이브러리·DB는 쓰지 않습니다.

## 문서

| 문서 | 내용 |
|---|---|
| [프로젝트 계획서](docs/) | 제출한 계획서 (docx, pdf) |
| [docs/rules.md](docs/rules.md) | 게임 규칙 상세 (수치, 예외 상황) |
| [docs/protocol.md](docs/protocol.md) | 서버·클라이언트 메시지 목록 |
| [credits.txt](credits.txt) | 사용한 이미지·소리의 출처와 라이선스 |

## 실행 방법

> 코드가 올라오면 이 부분을 채웁니다.

1. 서버 실행: `server.BluffServer` 실행 → 포트 `30000`으로 시작
2. 클라이언트 실행: `client.ClientMain` 실행 → 닉네임과 서버 IP(같은 PC면 `127.0.0.1`) 입력 후 접속
3. 한 PC에서 테스트할 때는 클라이언트를 여러 개 실행합니다.

## Eclipse에서 가져오기

> 프로젝트 파일이 올라오면 이 부분을 채웁니다.

1. `File > Import > General > Existing Projects into Workspace`
2. 이 저장소 폴더 선택
3. 프로젝트 인코딩이 **UTF-8**인지 확인 (`Project > Properties > Resource > Text file encoding`)

## 폴더 구조 (예정)

```
src/
  server/   BluffServer, AcceptServer, UserService, Room, RoomManager, Deck, Card,
            GameEngine, TurnTimer, Roulette, Item
  client/   ClientMain, NetworkClient, LobbyView, WaitingRoomView, GameView, ResultView
  common/   Protocol (명령어 상수)
images/     카드·테이블·아이템·룰렛 이미지
docs/       계획서, rules.md, protocol.md
```

## 작업 규칙

- 작업 전에 `git pull`, 작업 후 커밋하고 `git push`합니다.
- 메시지를 추가하거나 바꾸면 `docs/protocol.md`를 먼저 고칩니다.
- 규칙을 바꾸면 `docs/rules.md`를 먼저 고칩니다.
- 이미지·소리를 추가하면 `credits.txt`에 출처를 적습니다.
- 커밋 메시지는 무엇을 했는지 한 줄로 적습니다. 예: `로비 방 목록 화면 추가`
