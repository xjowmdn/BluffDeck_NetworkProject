# 블러프 덱 (Bluff Deck)

2~4명이 한 방에 모여 카드를 뒷면으로 내며 거짓말하고, 서로 의심하고, 들킨 사람이 러시안룰렛을 당기는 Java 소켓 기반 온라인 멀티플레이 카드 게임입니다.

- 과목: 네트워크프로그래밍 (신성 교수님)
- 팀: 8번 포트 — 임동욱(2271361, A), 송민근(2271376, B)
- 역할 (11/25 조정. 계획서 9장에서 게임 화면을 B가 모두 맡는 것으로 바꿈)
  - A 임동욱: 접속 화면, 로비·다중 방·대기실, 카드 분배, 내기·의심·판정, 배신자 모드, 채팅·이모티콘, UDP 음성채팅
  - B 송민근: 서버 기본 구조, 턴·라운드 진행, 서버 타이머, 러시안룰렛·탈락, 아이템 3종, 연결 끊김, 라운드 기록, 게임 화면(GameView), 결과 화면(ResultView)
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
   - 접속하면 로비 → 방 만들기·입장 → 대기실까지 됩니다. 방장이 게임 시작을 누르면 게임 화면(GameView)이 열립니다. 게임 화면에서 카드 내기, 의심, 아이템 사용을 할 수 있습니다. 타이머, 차례, 생존·안전·탈락 상태, 룰렛 결과와 당긴 횟수, 받은 아이템, 엿본 카드, 턴 방향, 라운드 기록도 보입니다. 게임이 끝나면 결과 화면(ResultView)에 승자와 사유, 순위, 사람별 기록이 나옵니다. `대기실로`를 누르면 대기실로 돌아가 다시 게임을 시작할 수 있고, `나가기`를 누르면 로비로 갑니다. 대기실과 게임 화면에서 같은 방 사람끼리 채팅과 이모티콘을 주고받을 수 있고, 배신자 모드(3명 이상)에서는 게임 화면 오른쪽에 내 역할과 고발 버튼이 나옵니다.
   - 음성채팅: 대기실과 게임 화면의 `말하기` 버튼이나 `T` 키를 누르고 있는 동안 같은 방 사람에게 들립니다(UDP, 서버 포트와 같은 번호). 채팅 칸에 글을 쓰는 중에는 `T`가 글자로 들어가므로 `F1` 키로 말합니다. 한 PC에서 창을 여러 개 켤 때는 말하는 창의 소리가 다른 창의 스피커로 나와 울릴 수 있으니 `음성 듣기`를 끕니다. 다른 PC에서 접속하려면 서버 PC의 방화벽에서 TCP와 UDP 30000을 모두 열어야 합니다.
   - 배경음악: 접속 화면, 로비, 대기실, 게임, 결과(승리·패배)마다 다른 곡이 반복해서 나옵니다. 어느 화면에서든 `배경음악`(게임 화면에서는 `음악`) 체크박스로 끄고, 끈 상태는 모든 화면에 같이 적용됩니다. 한 PC에서 창을 여러 개 켜면 음악이 겹치므로 한 창만 켜 둡니다.
   - 손 움직임 표시: 게임 중 내 손패 카드에 마우스를 올리면 다른 사람 화면의 내 이름 칸 오른쪽 작은 칸 5개 중 그 위치가 밝아집니다(UDP, 카드 종류는 보내지 않음).
3. 한 PC에서 테스트할 때는 클라이언트를 여러 개 실행합니다.

### 서버를 창 없이 실행 (배포용)

EC2처럼 화면이 없는 서버 컴퓨터에서는 창을 띄울 수 없으므로, 실행할 때 포트 번호를 주면 창 없이 바로 서버가 시작되고 로그는 콘솔에 출력됩니다. 포트 번호 없이 실행하면 지금처럼 창이 뜹니다. 서버에는 `server`, `common` 패키지만 있으면 됩니다.

1. 컴파일한 클래스로 실행 (저장소 폴더에서)
   ```
   javac -encoding UTF-8 -d out src/common/*.java src/server/*.java
   java -cp out server.BluffServer 30000
   ```
   `Bluff Deck Server Running.. (port 30000)`이 나오면 접속을 받을 수 있습니다. 숫자가 아닌 값을 주면 안내만 출력하고 끝납니다.
2. jar로 묶어서 실행 (서버 컴퓨터에는 jar 파일 하나만 올리면 됨)
   ```
   cd out
   jar cfe BluffServer.jar server.BluffServer server common
   java -jar BluffServer.jar 30000
   ```
   `cfe`의 `e`는 실행할 main 클래스를 정하는 옵션이라 `java -jar`만으로 실행됩니다. `out` 폴더와 jar 파일은 저장소에 올리지 않습니다.
3. EC2 보안 그룹 인바운드 규칙에서 **TCP 30000과 UDP 30000을 모두** 엽니다. 강의자료 21에서는 TCP만 열었지만, 이 게임은 음성채팅과 손 움직임 표시를 같은 번호의 UDP로 주고받기 때문에 UDP를 열지 않으면 게임은 되지만 음성과 손 움직임이 전달되지 않습니다.
4. 터미널(SSH)을 닫아도 서버가 계속 돌게 하려면 `nohup`으로 실행합니다. 로그는 `server.log`에 쌓입니다.
   ```
   nohup java -jar BluffServer.jar 30000 > server.log 2>&1 &
   tail -f server.log          # 로그 보기 (Ctrl+C로 보기만 끝냄)
   pkill -f BluffServer.jar    # 서버 끄기
   ```
5. 클라이언트에서는 서버 IP 칸에 EC2의 퍼블릭 IP를 입력합니다.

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
  common/   Protocol (명령어 상수)
  server/   BluffServer(서버 화면·접속자 목록), AcceptServer(접속 받기),
            UserService(클라이언트별 수신·명령어 분기)
            RoomManager(방 목록·만들기·입장·나가기), Room(방 하나)
            UdpServer(UDP 패킷(음성·손 움직임)을 받아 같은 방에 전달)
            Roulette(플레이어 한 명의 6칸 실린더),
            TurnTimer(턴 하나의 20초를 세는 스레드)
            Deck(카드 20장), CardTable(분배·내기 검사·판정, 소켓 없음),
            CardTableTest(CardTable 단독 테스트)
            GameEngine(턴·라운드 진행, 룰렛·탈락, 연결 끊김)
            Item(라운드마다 받는 아이템 1개. 효과는 GameEngine)
            Traitor(배신자·목표·고발 기록, 소켓 없음),
            TraitorTest(Traitor 단독 테스트)
  client/   ClientMain(접속 화면), NetworkClient(서버 연결·수신 스레드),
            LobbyView(로비), WaitingRoomView(대기실)
            GameView(게임 화면. 카드 뒤집기 FlipThread, 룰렛 연출 RouletteThread)
            TraitorPanel(게임 화면의 역할 표시·고발 칸),
            ChatPanel(대기실·게임 화면의 채팅·이모티콘 칸)
            VoiceClient(UDP 음성채팅: 마이크·재생, 손 움직임 보내기·받기)
            Res(공용 색상·글꼴·그림, 화면 꾸미기), Sound(효과음·배경음악 재생)
            ResultView(결과 화면. GameView 안에 붙는 패널)
images/     카드·동전·이모티콘·테이블·배경·제목·룰렛·아이템 그림 (도트, 2배 크기)
fonts/      Galmuri11 도트 글꼴과 라이선스(OFL.txt)
sounds/     8비트 효과음 17개와 화면별 배경음악 6곡 (bgm_*.wav)
docs/       계획서, rules.md, protocol.md
.project, .classpath, .settings/   Eclipse 프로젝트 설정 (같이 올림)
```

## Room ↔ GameEngine 연결

`GameEngine`은 자기 잠금 없이 항상 Room 잠금 안에서만 실행합니다. 잠금 순서는 RoomManager → Room → UserService이고, Room 잠금 안에서 `Thread.sleep`을 쓰거나 RoomManager를 부르면 안 됩니다.

| 누가 가진 메서드 | 메서드 | 하는 일 | 부르는 곳 |
|---|---|---|---|
| Room (있음) | `Vector<UserService> getUsers()` | 방 사람 목록 복사본 (입장 순서 = 턴 순서) | GameEngine |
| Room (있음) | `void WriteAll(String msg)` | 방 전체 전송 | GameEngine |
| Room (있음) | `boolean isTraitorMode()` | 배신자 모드 여부 | GameEngine |
| UserService (있음) | `void WriteOne(String msg)` | 본인에게만 전송 (손패, 역할 등) | GameEngine |
| Room (있음) | `void gameAction(UserService user, String[] args)` | `PLAY`, `DOUBT`, `USE_ITEM`, `ACCUSE`를 잠금 안에서 `game.handle()`로 넘김 | UserService |
| Room (있음) | `void timerTick(int turnNo, int remain)` | 1초마다 잠금 안에서 `game.onTimer()` 호출 | `TurnTimer.tick()` |
| Room (있음) | `void timerTimeout(int turnNo)` | 시간 초과 때 잠금 안에서 `game.onTimeout()` 호출 | `TurnTimer.timeout()` |
| Room (있음) | `void roundWaitDone()` | `ROUND_END` 후 대기가 끝나면 잠금 안에서 `game.nextRound()` 호출 | 잠금 밖 대기 스레드 |
| Room (있음) | `void rouletteWaitDone()` | `ROULETTE` 후 대기가 끝나면 잠금 안에서 `game.afterRoulette()` 호출 | 잠금 밖 대기 스레드 |
| GameEngine (B, 있음) | `GameEngine(Room room)` + `void start()` | 게임 시작 | `Room.startGame()` |
| GameEngine (B, 있음) | `void handle(UserService user, String[] args)` | 턴 확인 후 게임 명령 처리 | `Room.gameAction()` |
| GameEngine (B, 있음) | `void onTimer(int turnNo, int remain)` | 현재 턴 번호일 때만 `TIMER` 전송 | `Room.timerTick()` |
| GameEngine (B, 있음) | `void onTimeout(int turnNo)` | 현재 턴 번호일 때만 시간 초과 처리 | `Room.timerTimeout()` |
| GameEngine (B, 있음) | `void nextRound()` | 다음 라운드 시작 | `Room.roundWaitDone()` |
| GameEngine (B, 있음) | `void afterRoulette()` | 미뤄 둔 룰렛 탈락 알림(`PLAYER_OUT`)을 보내고, 게임이 안 끝났으면 다음 턴이나 라운드 종료 | `Room.rouletteWaitDone()` |
| GameEngine (B, 있음) | `void playerLeft(UserService user)` | 게임 중 나감·끊김 처리 | `Room.removeUser()` |
| GameEngine (B, 있음) | `boolean isOver()` | 게임이 끝났는지 알려 줌. 엔진은 `GAME_OVER`만 보내고, 대기 상태 복귀와 로비 목록 갱신은 Room이 함 | Room (GameEngine 호출이 끝날 때마다) |

`GameEngine.java`를 추가하면서 `Room.java`의 `// [GameEngine 연결] ` 표시를 지워 연결했습니다.

- `TurnTimer`는 `new TurnTimer(room, 턴번호)`로 만들고, 1초마다 `room.timerTick()`, 0초가 되면 `room.timerTimeout()`을 부릅니다.
- `ROUND_END` 뒤에는 `GameEngine` 안의 `RoundWait` 스레드가 잠금 밖에서 3초(`GameEngine.ROUND_WAIT_SECONDS`) 기다린 뒤 `room.roundWaitDone()`을 부릅니다.
- `ROULETTE` 뒤에는 `GameEngine` 안의 `RouletteWait` 스레드가 잠금 밖에서 3초(`GameEngine.ROULETTE_WAIT_SECONDS`) 기다린 뒤 `room.rouletteWaitDone()`을 부릅니다.
- 탈락한 사람은 `GameEngine`의 플레이어 목록(턴 순서)에서 빠지고, 방에는 남아 관전합니다.

### GameEngine에서 CardTable 쓰는 방법

| 상황 | 호출 |
|---|---|
| 라운드 시작 | `startRound(살아 있는 닉네임 목록)` → `roundStartMessage(번호)`를 방 전체에, `handMessage(닉네임)`을 각자에게 전송 |
| `PLAY` | `play(닉네임, args[2])`가 null이면 `playedMessage()`를 방 전체에, `handMessage(닉네임)`을 본인에게 전송. null이 아니면 그 문장을 `ERROR`로 전송 |
| `DOUBT` | `hasLastPlay()` 확인 → `isLie()`, `getLastPlayer()`로 룰렛 당길 사람 결정 → `revealMessage(의심한 사람)` 전송 → `clearLastPlay()` |
| 강제 검사 | `play()` 후 `revealMessage(null)` 전송, 판정은 `DOUBT`와 같음 |
| 시간 초과 | `autoPlay(닉네임)` 후 `PLAY`와 같이 전송 |
| 탈락·나감 | `removePlayer(닉네임)` |
| 엿보기 | `peekCard(닉네임)`의 카드 1장을 쓴 본인에게만 `PEEK_RESULT`로 전송 |
| 강제 검사·라운드 종료 판단 | `countHolders()`, `getHandCount(닉네임)` |

## 그림·글꼴 쓰는 법 (client/Res)

| 쓰는 곳 | 코드 | 설명 |
|---|---|---|
| 글꼴 | `Res.FONT_NORMAL`, `Res.FONT_BOLD` (12), `Res.FONT_TITLE` (24), `Res.FONT_BIG` (48) | Galmuri11 도트 글꼴. 12의 배수 크기에서 선명함 |
| 색 | `Res.INK`, `Res.CREAM`, `Res.GOLD`, `Res.WOOD_MID` 등 | 그림과 같은 팔레트 |
| 카드 | `Res.card("GOLD")`, `Res.CARD_BACK` (72x104), `Res.mini("GOLD")`, `Res.MINI_BACK` (30x42) | 카드 코드를 그대로 넣으면 됨 |
| 동전 | `Res.coin("GOLD")` (32x32) | 테이블 카드 표시 등 |
| 이모티콘 | `Res.emoji(0~5)` (32x32) | 채팅 버튼, 채팅 내용(그림으로 표시), 플레이어 칸 |
| 마이크 | `Res.VOICE` (24x24) | 말하는 사람의 플레이어 칸 |
| 룰렛 | `Res.roulette(0~11)`, `Res.ROULETTE_BANG` (80x80) | 실린더를 30도씩 돌린 12장과 탈락 표시. 범위 밖 번호는 0번 |
| 아이템 | `Res.item(Protocol.PEEK)` 등 (32x32) | 엿보기·역회전·재장전. 그 밖의 값이면 null. 게임 화면의 아이템 사용 버튼 |
| 뒤집기 연출 | `Res.narrow(그림, 폭)` | 폭만 줄인 그림 (도트가 번지지 않게 SCALE_REPLICATE) |
| 배경 | `new Res.ImagePanel(Res.BACKGROUND)`, `Res.TABLE` (670x166) | contentPane이나 테이블 패널에 그림 |
| 꾸미기 | `Res.decorate(contentPane)`, `Res.addBoard(contentPane, x, y, w, h)` | 화면을 다 만든 뒤 한 번 부르면 라벨·버튼·입력칸 모양이 바뀜. 판은 마지막에 붙임 |

- 그림은 1배 도트를 정확히 2배로 키워 저장했으므로 화면에서 크기를 바꾸지 않고 그대로 씁니다. 새 그림도 같은 방식(2배)으로 맞춥니다.
- 그림·글꼴은 프로젝트 폴더 기준 상대 경로(`images/...`, `fonts/...`)로 읽습니다. Eclipse에서 실행하면 그대로 됩니다.
- 그림을 추가하면 `credits.txt`에 한 줄 적습니다.

효과음은 `Sound.play("이름")`으로 냅니다(`sounds/이름.wav`). 소리 장치가 없어도 게임은 그대로 진행됩니다. 배경음악은 화면이 바뀔 때 `Sound.playBgm("이름")`으로 `sounds/bgm_이름.wav`를 반복 재생합니다(title 접속, lobby 로비, room 대기실, game 게임, win/lose 결과). 같은 곡이면 끊지 않고 이어지고, 체크박스는 `Sound.setBgmOn`을 부릅니다. 승패 효과음은 결과 곡 위에 짧게 겹쳐 울립니다. 자바 기본 기능으로는 mp3를 재생할 수 없어서 소리는 모두 wav입니다.

| 이름 | 쓰는 곳 | 이름 | 쓰는 곳 |
|---|---|---|---|
| click | 꾸민 버튼 | pick | 손패 고르기 |
| play | 카드 냄 | flip / doubt | 강제 검사 / 의심으로 공개 |
| truth / lie | 뒤집기 끝(진실/거짓) | safe / bang | 룰렛 생존 / 탈락 |
| spin | 룰렛 돌리기 시작 | turn | 내 차례 |
| tick | 내 차례 남은 5초 | start | 라운드 시작 |
| win / lose | 결과 | chat / pop | 채팅 / 이모티콘 |

## 작업 규칙

- 작업 전에 `git pull`, 작업 후 커밋하고 `git push`합니다.
- 메시지를 추가하거나 바꾸면 `docs/protocol.md`를 먼저 고칩니다.
- 규칙을 바꾸면 `docs/rules.md`를 먼저 고칩니다.
- 이미지·소리를 추가하면 `credits.txt`에 출처를 적습니다.
- 커밋 메시지는 무엇을 했는지 한 줄로 적습니다. 예: `로비 방 목록 화면 추가`
