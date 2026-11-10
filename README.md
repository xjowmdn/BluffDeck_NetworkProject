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

1. 서버 실행: `server.BluffServer` 실행 → 포트 `30000` 확인 후 `Server Start` 클릭. 접속이 오면 로그창에 `새 접속: IP:포트`가, 메시지를 주고받으면 `[받음]` `[보냄]` 줄이 찍힙니다.
2. 클라이언트 실행: `client.ClientMain` 실행 → 닉네임과 서버 IP(같은 PC면 `127.0.0.1`) 입력 후 `접속` 클릭(또는 Enter). 결과는 버튼 아래 줄에 표시됩니다.
   - 지금은 접속 성공까지만 됩니다. 로비 화면은 11주차에 연결합니다.
3. 한 PC에서 테스트할 때는 클라이언트를 여러 개 실행합니다.

## Eclipse에서 가져오기

저장소 폴더 자체가 Eclipse 프로젝트(`BluffDeck`)입니다. 새 프로젝트를 만들지 말고 가져오기만 합니다.

1. `git clone` 받은 폴더를 workspace 밖 아무 곳에 둡니다.
2. Eclipse에서 `File > Import > General > Existing Projects into Workspace`를 선택합니다.
3. `Select root directory`에 저장소 폴더를 고르고, `Copy projects into workspace`는 **체크하지 않습니다** (체크하면 git 폴더와 따로 놀게 됩니다).
4. JDK 21, 인코딩 UTF-8로 설정되어 있으니 그대로 쓰면 됩니다.
5. 새 패키지나 클래스는 `src` 아래에 만듭니다. `bin/`은 git에 올라가지 않습니다.

## 폴더 구조

```
src/
  common/   Protocol (명령어 상수)                                  ← 있음
  server/   BluffServer(서버 화면·접속자 목록), AcceptServer(접속 받기),
            UserService(클라이언트별 수신·LOGIN 처리)                 ← 있음
            Room, RoomManager, Deck, Card,
            GameEngine, TurnTimer, Roulette, Item                    ← 예정
  client/   ClientMain(접속 화면), NetworkClient(서버 연결·수신 스레드)  ← 있음
            LobbyView, WaitingRoomView, GameView, ResultView         ← 예정
images/     카드·테이블·아이템·룰렛 이미지                            ← 예정
docs/       계획서, rules.md, protocol.md
.project, .classpath, .settings/   Eclipse 프로젝트 설정 (같이 올림)
```

## 작업 규칙

- 작업 전에 `git pull`, 작업 후 커밋하고 `git push`합니다.
- 메시지를 추가하거나 바꾸면 `docs/protocol.md`를 먼저 고칩니다.
- 규칙을 바꾸면 `docs/rules.md`를 먼저 고칩니다.
- 이미지·소리를 추가하면 `credits.txt`에 출처를 적습니다.
- 커밋 메시지는 무엇을 했는지 한 줄로 적습니다. 예: `로비 방 목록 화면 추가`
