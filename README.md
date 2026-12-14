# OK RADIO

대한민국 지상파 라디오와 인터넷 음악방송을 한 앱에서 듣는 Android 앱입니다. 채널 목록과 스트림 주소는 Firebase Cloud Functions가 중개합니다.

- 버전: 1.0 (`versionCode 1`)
- 지원: Android 7.0(API 24) 이상, 대상 API 34
- 패키지: `com.example.broadcast`
- 성격: 개인 포트폴리오·학습용 프로젝트 ([법적 고지](#법적-고지) 참고)

## APK 내려받기

**[OK RADIO 1.0 APK 내려받기](https://github.com/okman82/okradio/raw/main/release/ok-radio-1.0.apk)** (약 15MB, 디버그 서명, 2026-09-10 빌드)

설치 전에 [설치와 권한](#5-설치와-권한)을 확인하세요.

## 주요 기능

### 채널
- **지상파 라디오**: 193개 채널(KBS, MBC, SBS, CBS, CPBC, FEBC, BBS, TBN, TBS, WBS, EBS, 국악방송, AFN, 지역 공동체 라디오 등)을 방송사별로 묶어 표시
- **음악방송**: inLive 공개 API의 방송 중인 채널(최대 50개)
- **즐겨찾기** 탭
- 채널명 검색, 지상파 지역 필터(9개 권역)
- 재생에 실패한 채널에는 "점검중" 배지 표시 (재생에 성공하면 사라짐)

### 재생
- 백그라운드 재생과 시스템 미디어 알림
- 상세(재생) 화면: 재생/일시정지, 앱 볼륨, 즐겨찾기, 점검중 배지
- 하단 미니 플레이어
- 재생 오류 시 자동 재연결(3회, 3초 간격)
- 종료 타이머: 15/30/60/90분 또는 1~999분 직접 입력, 일시정지·재개

### 알람
- 지정한 시각에 즐겨찾기 채널을 자동 재생
- 오전/오후 시간 선택, 요일 반복 또는 1회
- 알람별 볼륨
- 10분 다시 울림
- 재부팅 후 자동 재등록

### 그 밖에
- 테마 3종: 네온, 스튜디오, 포근
- 설정: 알림, 백그라운드 재생, 모바일 데이터 사용, 자동 재연결, 테마
- 카카오톡 공유, 이용약관, 개인정보처리방침
- 빈티지 라디오 모양의 앱 아이콘과 스플래시

## 화면

에뮬레이터(Pixel 7, Android 14)에서 캡처했습니다.

### 채널 목록

<table>
  <tr>
    <td align="center" valign="top"><img src="docs/screenshots/splash.png" width="240" alt="시작 화면"><br><sub><b>시작 화면</b></sub></td>
    <td align="center" valign="top"><img src="docs/screenshots/terrestrial.png" width="240" alt="지상파 라디오"><br><sub><b>지상파 라디오</b></sub></td>
    <td align="center" valign="top"><img src="docs/screenshots/music.png" width="240" alt="음악방송"><br><sub><b>음악방송</b></sub></td>
  </tr>
  <tr>
    <td align="center" valign="top"><img src="docs/screenshots/favorites.png" width="240" alt="즐겨찾기"><br><sub><b>즐겨찾기</b></sub></td>
  </tr>
</table>

### 재생

<table>
  <tr>
    <td align="center" valign="top"><img src="docs/screenshots/player.png" width="240" alt="재생 화면"><br><sub><b>재생 화면</b></sub></td>
    <td align="center" valign="top"><img src="docs/screenshots/miniplayer.png" width="240" alt="하단 미니 플레이어"><br><sub><b>하단 미니 플레이어</b></sub></td>
    <td align="center" valign="top"><img src="docs/screenshots/sleep-timer.png" width="240" alt="종료 타이머"><br><sub><b>종료 타이머</b></sub></td>
  </tr>
</table>

### 알람

<table>
  <tr>
    <td align="center" valign="top"><img src="docs/screenshots/alarm-list.png" width="240" alt="알람 목록"><br><sub><b>알람 목록</b></sub></td>
    <td align="center" valign="top"><img src="docs/screenshots/alarm-edit.png" width="240" alt="알람 추가"><br><sub><b>알람 추가</b></sub></td>
    <td align="center" valign="top"><img src="docs/screenshots/time-picker.png" width="240" alt="시간 선택"><br><sub><b>시간 선택</b></sub></td>
  </tr>
  <tr>
    <td align="center" valign="top"><img src="docs/screenshots/alarm-ringing.png" width="240" alt="알람이 울릴 때"><br><sub><b>알람이 울릴 때</b></sub></td>
  </tr>
</table>

### 메뉴·설정·테마

<table>
  <tr>
    <td align="center" valign="top"><img src="docs/screenshots/menu.png" width="240" alt="메뉴"><br><sub><b>메뉴</b></sub></td>
    <td align="center" valign="top"><img src="docs/screenshots/settings.png" width="240" alt="설정 (네온 테마)"><br><sub><b>설정 (네온 테마)</b></sub></td>
  </tr>
  <tr>
    <td align="center" valign="top"><img src="docs/screenshots/theme-studio.png" width="240" alt="스튜디오 테마"><br><sub><b>스튜디오 테마</b></sub></td>
    <td align="center" valign="top"><img src="docs/screenshots/theme-warm.png" width="240" alt="포근 테마"><br><sub><b>포근 테마</b></sub></td>
  </tr>
</table>

## 기술 스택

| 영역 | 사용 기술 |
|---|---|
| 앱 | Kotlin, MVVM, ViewBinding, Coroutines/Flow |
| 재생 | Media3 1.4.1 (ExoPlayer, HLS, MediaSessionService) |
| 로컬 저장 | Room 2.6.1, SharedPreferences |
| 서버 | Firebase Cloud Functions v2 (TypeScript, Node 20, `asia-northeast3`) |
| 로그인·동기화 | Firebase 익명 인증, Cloud Firestore |
| 이미지 | Coil |
| 빌드 | Gradle 9.3.0, AGP 8.5.2, JDK 25 툴체인(바이트코드 17) |

## 구조

```mermaid
flowchart LR
    subgraph App["Android 앱"]
        UI["화면 (Activity/Fragment)"] --> PC["PlaybackController"]
        PC --> PS["PlaybackService<br/>(ExoPlayer 1개)"]
        UI --> Repo["Repository"]
        Repo <--> Room[("Room")]
    end
    Repo -- "getChannelList" --> FN["Cloud Functions"]
    PS -- "getStreamUrl" --> FN
    Repo <-- "즐겨찾기·알람" --> FS[("Firestore")]
    FN --> Up["방송사 / inLive"]
    PS -- "스트림 재생" --> Up
```

- ExoPlayer는 `PlaybackService`가 하나만 소유하고, 화면은 `PlaybackController`를 통해서만 명령합니다.
- 앱은 채널 ID만 넘기고, 실제 스트림 주소는 서버가 찾습니다. 방송사 쪽 방식이 바뀌면 함수만 고쳐 배포합니다.
- 고정 주소 채널(136개)은 그대로 반환하고, 나머지(57개)는 방송사별 파서가 매번 조회합니다.

### 폴더

```
app/src/main/java/com/example/broadcast/
  alarm/       알람 예약, 수신, 재부팅 처리
  data/        Room, 설정, 원격 호출, Repository
  di/          ServiceLocator
  playback/    재생 서비스, 컨트롤러, 종료 타이머
  ui/          화면
functions/src/gateway/
  terrestrialCatalog.ts   지상파 채널 목록
  getChannelList.ts       채널 목록 함수
  getStreamUrl.ts         스트림 주소 함수
  parsers/                방송사별 파서 (KBS, MBC, 부산MBC, SBS, AFN)
  inliveClient.ts         inLive 연동
docs/            설계 문서 (초기 설계 기준이라 현재 구현과 다른 부분이 있음)
firestore.rules  Firestore 보안 규칙
release/         설치용 APK
```

## 시작하기

### 1. 준비물
- Android Studio
- Node.js 20, Firebase CLI (`npm i -g firebase-tools`)
- Firebase 프로젝트 (Cloud Functions 배포에는 Blaze 요금제 필요)

### 2. Firebase 설정
1. 콘솔에서 Authentication의 **익명 로그인**을 켭니다.
2. Firestore 데이터베이스를 만듭니다.
3. Android 앱(`com.example.broadcast`)을 등록하고 `google-services.json`을 `app/`에 넣습니다.
4. 다른 프로젝트를 쓴다면 `.firebaserc`의 프로젝트 ID(`ok-broadcast-app`)를 바꿉니다.

### 3. 서버 배포

함수 의존성을 설치합니다.

```bash
npm --prefix functions install
```

함수를 배포합니다.

```bash
firebase deploy --only functions
```

보안 규칙을 배포합니다. 콘솔의 현재 규칙을 덮어씁니다.

```bash
firebase deploy --only firestore:rules
```

### 4. 앱 빌드

Android Studio에서 프로젝트 **루트 폴더**를 열거나, 터미널에서 빌드합니다.

```bash
./gradlew :app:assembleDebug
```

결과물은 `app/build/outputs/apk/debug/`에 생깁니다.

프로젝트 경로에 한글이 있어 `gradle.properties`에 `android.overridePathCheck=true`를 넣어 두었습니다.

### 5. 설치와 권한
1. APK를 여는 앱(파일, 카카오톡 등)에 "알 수 없는 앱 설치"를 허용합니다.
2. 알람 화면에서 안내가 나오면 **"알람 및 리마인더"** 권한을 켭니다. 켜지 않으면 알람이 울리지 않습니다.
3. Android 13 이상에서 종료 타이머 알림을 보려면 시스템 설정에서 앱 알림을 켭니다. 앱이 권한을 직접 요청하지는 않습니다.

## 데이터

| 데이터 | 저장 위치 |
|---|---|
| 즐겨찾기 | Room + Firestore `users/{uid}/favorites` |
| 알람 | Room + Firestore `users/{uid}/alarms` |
| 설정 | 기기에만 저장 |

- 로컬 DB가 기준이고, 원격 변경은 `updatedAt`이 더 최신인 쪽을 반영합니다.
- 익명 로그인이므로 다른 기기와는 공유되지 않습니다. 재설치 후 복구도 보장되지 않습니다.
- DB 스키마가 바뀌면 로컬 데이터를 새로 만듭니다(`fallbackToDestructiveMigration`).

## 문제 해결

| 증상 | 확인할 것 |
|---|---|
| 채널 목록이 안 나옴 | 익명 로그인 사용 설정, Functions 배포 상태, 네트워크 |
| 특정 채널만 "점검중" | 방송사 서버 상태 또는 주소 변경. 카탈로그나 파서를 수정해 함수 재배포 |
| 알람이 안 울림 | "알람 및 리마인더" 권한, Logcat의 `AlarmDebug` 태그 |
| 즐겨찾기가 콘솔에 안 올라감 | Firestore 보안 규칙 만료 여부 |

adb로 기기를 확인하는 명령(Windows PowerShell):

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" devices
```

## 알려진 제한과 남은 작업

- [ ] 알람의 원격 수신이 앱 시작 때 연결되지 않고, 알람을 저장·삭제·전환할 때 연결됨
- [ ] 개인정보처리방침의 "재설치 시 복구" 문구가 실제보다 과장됨
- [ ] `firestore.rules`는 작성만 했고 배포 전
- [ ] 알림 권한(Android 13+) 요청 화면 없음
- [ ] 릴리스 서명 설정 없음 (배포 APK는 디버그 서명)
- [ ] 패키지명이 `com.example.*`라 Play 스토어 등록 전에 변경 필요
- [ ] 자동화 테스트 없음

## 법적 고지

지상파 방송의 스트림 주소는 공식 API가 아닌 방송사 웹·앱의 내부 주소와 공개된 재생목록([radio.bsod.kr](https://github.com/BSofDeath/radio.bsod.kr))을 참고했습니다. 학습·포트폴리오 목적이며, 공개 배포나 상용 서비스에는 각 방송사의 이용 허락과 법률 검토가 필요합니다. 방송 콘텐츠의 권리는 각 방송사에 있습니다.
