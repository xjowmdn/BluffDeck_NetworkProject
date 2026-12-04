package common;

// 서버와 클라이언트가 같이 쓰는 프로토콜 상수 모음
// 메시지 형식과 의미는 docs/protocol.md 를 참고
// 명령어를 문자열로 직접 쓰지 말고 이 상수를 써야 오타를 막을 수 있다.
public class Protocol {

	// ---------- 공통 ----------
	public static final int PORT = 30000; // 서버 포트 번호
	public static final String SEP = "|"; // 명령어와 인자 사이 구분자 (보낼 때 사용)
	public static final String SEP_REGEX = "\\|"; // split()에 넣을 때는 | 앞에 \\ 를 붙여야 함
	public static final String LIST_SEP = ","; // 인자 안에서 여러 값을 나눌 때
	public static final String ITEM_SEP = ";"; // 목록 안의 항목을 나눌 때 (ROOM_LIST)
	public static final String EMPTY = "-"; // 값이 없는 칸
	public static final int NAME_MAX = 10; // 닉네임 최대 글자 수
	public static final int ROOM_NAME_MAX = 15; // 방 이름 최대 글자 수
	public static final int CHAT_MAX = 100; // 채팅 한 번에 보낼 수 있는 최대 글자 수
	public static final int EMOJI_COUNT = 6; // 이모티콘 개수 (번호 0~5)

	// ---------- 1. 접속 ----------
	public static final String LOGIN = "LOGIN";
	public static final String LOGIN_OK = "LOGIN_OK";
	public static final String LOGIN_FAIL = "LOGIN_FAIL";
	public static final String LOGOUT = "LOGOUT";

	// ---------- 2. 로비·방 ----------
	public static final String ROOM_LIST_REQ = "ROOM_LIST_REQ";
	public static final String ROOM_LIST = "ROOM_LIST";
	public static final String ROOM_CREATE = "ROOM_CREATE";
	public static final String ROOM_JOIN = "ROOM_JOIN";
	public static final String ROOM_JOIN_OK = "ROOM_JOIN_OK";
	public static final String ROOM_JOIN_FAIL = "ROOM_JOIN_FAIL";
	public static final String ROOM_LEAVE = "ROOM_LEAVE";

	// ---------- 3. 대기실 ----------
	public static final String ROOM_INFO = "ROOM_INFO";
	public static final String TRAITOR_MODE = "TRAITOR_MODE";
	public static final String GAME_START = "GAME_START";
	public static final String GAME_STARTED = "GAME_STARTED";

	// ---------- 4. 카드 분배 ----------
	public static final String ROUND_START = "ROUND_START";
	public static final String HAND = "HAND";

	// ---------- 5. 내기·의심·판정 ----------
	public static final String PLAY = "PLAY";
	public static final String PLAYED = "PLAYED";
	public static final String DOUBT = "DOUBT";
	public static final String REVEAL = "REVEAL";

	// ---------- 6. 턴·라운드 진행 ----------
	public static final String TURN = "TURN";
	public static final String TIMER = "TIMER";
	public static final String TIMEOUT = "TIMEOUT";
	public static final String SAFE = "SAFE";
	public static final String FORCE_CHECK = "FORCE_CHECK";
	public static final String ROUND_END = "ROUND_END";

	// ---------- 7. 러시안룰렛·게임 종료 ----------
	public static final String ROULETTE = "ROULETTE";
	public static final String PLAYER_OUT = "PLAYER_OUT";
	public static final String GAME_OVER = "GAME_OVER";

	// ---------- 8. 아이템 ----------
	public static final String ITEM = "ITEM";
	public static final String USE_ITEM = "USE_ITEM";
	public static final String ITEM_USED = "ITEM_USED";
	public static final String PEEK_RESULT = "PEEK_RESULT";

	// ---------- 9. 배신자 모드 ----------
	public static final String ROLE = "ROLE";
	public static final String ACCUSE = "ACCUSE";
	public static final String ACCUSE_RESULT = "ACCUSE_RESULT";

	// ---------- 10. 채팅·이모티콘 ----------
	public static final String CHAT = "CHAT";
	public static final String CHAT_MSG = "CHAT_MSG";
	public static final String EMOJI = "EMOJI";
	public static final String EMOJI_MSG = "EMOJI_MSG";

	// ---------- 11. 오류 ----------
	public static final String ERROR = "ERROR";

	// ---------- 12. UDP ----------
	public static final String UDP_KEY = "UDP_KEY"; // 이것만 TCP로 보낸다
	// UDP 패킷의 첫 바이트(종류)
	public static final int UDP_HELLO = 1;
	public static final int UDP_VOICE = 2;
	public static final int UDP_HOVER = 3; // 손 움직임: 마우스를 올린 손패 칸 번호 (F16, 송민근 추가)
	public static final int HOVER_NONE = 255; // 손패 칸에서 마우스를 뗌. 칸은 1바이트(0~255)라서 칸 번호와 겹치지 않는 255를 쓴다 (송민근 추가)
	public static final int VOICE_BYTES = 640; // 음성 패킷 하나의 최대 소리 크기 (8000Hz 16비트 0.04초)

	// ---------- 메시지 안에 들어가는 값 ----------
	// 카드 종류
	public static final String GOLD = "GOLD"; // 금화
	public static final String SILVER = "SILVER"; // 은화
	public static final String BRONZE = "BRONZE"; // 동화
	public static final String WILD = "WILD"; // 와일드

	// 아이템 종류
	public static final String PEEK = "PEEK"; // 엿보기
	public static final String REVERSE = "REVERSE"; // 역회전
	public static final String RELOAD = "RELOAD"; // 재장전

	// 방 상태 (ROOM_LIST)
	public static final String WAIT = "WAIT";
	public static final String PLAYING = "PLAY";

	// 켜기·끄기 (TRAITOR_MODE, ROOM_INFO)
	public static final String ON = "ON";
	public static final String OFF = "OFF";

	// 판정 결과 (REVEAL)
	public static final String LIE = "LIE";
	public static final String TRUTH = "TRUTH";

	// 룰렛 결과 (ROULETTE)
	public static final String ALIVE = "SAFE"; // 이름이 위의 SAFE(손패 소진)와 겹쳐서 ALIVE로 둠
	public static final String DEAD = "DEAD";

	// 탈락 사유 (PLAYER_OUT)
	public static final String OUT_ROULETTE = "ROULETTE";
	public static final String OUT_DISCONNECT = "DISCONNECT";

	// 게임 종료 사유 (GAME_OVER)
	public static final String WIN_LAST = "LAST";
	public static final String WIN_TRAITOR = "TRAITOR";

	// 역할 (ROLE)
	public static final String TRAITOR = "TRAITOR";
	public static final String NORMAL = "NORMAL";

	// 고발 결과 (ACCUSE_RESULT)
	public static final String SUCCESS = "SUCCESS";
	public static final String FAIL = "FAIL";

	// 의심 가능 여부 (TURN)
	public static final String YES = "Y";
	public static final String NO = "N";
}
