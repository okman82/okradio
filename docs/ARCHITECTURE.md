# 시스템 아키텍처 청사진 — 국내 실시간 라디오·음악방송 스트리밍 앱

> 개인 포트폴리오 프로젝트. 요구사항 4개 영역(탭 UI/통합 재생, 백엔드 프록시, 즐겨찾기 동기화, 핵심 샘플코드)에 대한 설계 근거를 담는다.

## 0. 법적/윤리적 고지
- 지상파(KBS/MBC/SBS/CPBC 등)의 스트림 주소는 **공식 문서화된 API가 아닌 웹/앱이 사용하는 내부 엔드포인트**를 참고한 것이다. 이 프로젝트는 학습·포트폴리오 목적이며, 상용 서비스로 배포하려면 각 방송사와 별도 제휴·이용약관 검토가 필요하다.
- 인라이브(inLive) `liveList`는 공개 문서에 게시된 공식 OpenAPI이므로 이용정책(최대 50건/요청 등)만 준수하면 된다.
- Cloud Functions 프록시를 두는 이유는 "인증키를 숨기기 위함"이 아니라(대상 API 대부분 무인증) **①앱-업스트림 결합도 제거 ②캐싱 ③이종 응답의 통합 스키마화**다. 아래 6절에서 상세 설명한다.

---

## 1. 시스템 컴포넌트 다이어그램

```mermaid
flowchart LR
    subgraph Client["Android App (Kotlin, MVVM)"]
        UI["ViewPager2 + TabLayout\n(지상파 탭 / 음악방송 탭)"]
        VM["ViewModel 계층"]
        Repo["Repository 계층"]
        Player["PlaybackService\n(Media3 MediaSessionService\n+ 단일 ExoPlayer)"]
        Room[("Room DB\n(FavoriteEntity, 캐시)")]
        UI --> VM --> Repo
        Repo --> Player
        Repo <--> Room
    end

    subgraph GCP["Google Cloud Platform"]
        Auth["Firebase Auth"]
        FS[("Firestore\nusers/{uid}/favorites")]
        FN["Cloud Functions\ngetStreamUrl (Gateway)"]
    end

    subgraph Upstream["외부 업스트림"]
        Inlive["inLive OpenAPI\napi.inlive.co.kr/openapi/liveList"]
        KBS["KBS 내부 API"]
        MBC["MBC 내부 API"]
        SBS["SBS / CPBC ..."]
    end

    Repo -- "인증 토큰" --> Auth
    Repo -- "즐겨찾기 R/W" --> FS
    Repo -- "getStreamUrl(channelId, sourceType)" --> FN
    FN --> Inlive
    FN --> KBS
    FN --> MBC
    FN --> SBS
    FN -- "정규화된 {streamUrl, streamType}" --> Repo
    Repo --> Player
```

---

## 2. 클라이언트 계층 (MVVM)

```
View (Activity/Fragment)
   ↓ observe (StateFlow/LiveData)
ViewModel  (ChannelListViewModel, PlayerViewModel, FavoriteViewModel)
   ↓ 호출
Repository  (ChannelRepository, FavoriteRepository)
   ↓                              ↓
RemoteDataSource               LocalDataSource
(StreamGatewayService,          (Room: FavoriteDao)
 Firestore)
```

- 두 탭(지상파/음악방송)은 **같은 `ChannelListViewModel` 계약**(`StateFlow<List<Channel>>`, `fun onChannelClick(channel)`)을 쓰고, 내부적으로 주입되는 `ChannelRepository` 구현체만 다르다. Fragment/화면 재사용률을 극대화하기 위함.
- 재생 상태(`PlaybackState`)는 `PlaybackController`가 `MediaController`를 감싸 `StateFlow`로 노출 — UI는 ExoPlayer를 직접 참조하지 않는다.

---

## 3. 탭 UI 구성

- `MainActivity`가 `ViewPager2` + `TabLayoutMediator`를 호스팅, 2개 Fragment(`TerrestrialFragment`, `MusicFragment`)를 페이지로 등록.
- 두 Fragment는 `ChannelListFragment`(추상 베이스 or 공통 컴포지션)를 공유하고 `sourceType`만 다르게 주입 → 리스트 UI/클릭 처리/로딩·에러 상태 처리를 중복 없이 재사용.
- 채널 클릭 시 `PlaybackController.play(channel)` 호출 → 아래 4절의 재생 파이프라인으로 위임.

---

## 4. 통합 재생 아키텍처 (Media3 / ExoPlayer)

**핵심 원칙: 앱 프로세스 전체에서 ExoPlayer 인스턴스는 하나.** `PlaybackService`(→ `MediaSessionService` 상속)가 소유하고, UI는 `MediaController`를 통해서만 명령을 보낸다.

```mermaid
sequenceDiagram
    participant UI as Fragment/ViewModel
    participant PC as PlaybackController
    participant MC as MediaController
    participant PS as PlaybackService (MediaSessionService)
    participant EX as ExoPlayer (단일 인스턴스)
    participant FN as Cloud Functions

    UI->>PC: play(channel)
    PC->>FN: getStreamUrl(channelId, sourceType)
    FN-->>PC: {streamUrl, streamType}
    PC->>MC: setMediaItem(MediaItem) + play()
    MC->>PS: (바인더 IPC)
    PS->>EX: setMediaItem / prepare / play
    Note over EX: MediaSource.Factory가<br/>streamType에 따라<br/>HLS or Progressive(Icecast) 선택
    EX-->>PS: 재생 상태 콜백
    PS-->>MC: PlaybackState 브로드캐스트
    MC-->>PC: StateFlow 업데이트
    PC-->>UI: UI 갱신 (재생 버튼, 진행바 등)
```

- **스트림 타입 분기**: `streamType == "hls"` → `HlsMediaSource.Factory`, `streamType in ["icecast", "pls"]` → `ProgressiveMediaSource.Factory` (ICY 메타데이터는 `MetadataOutput`/`IcyHeaders` 리스너로 곡 정보 파싱). 둘 다 `DefaultMediaSourceFactory`에 `setDataSourceFactory` + 필요한 extractor를 등록해 **단일 `Player` 인스턴스가 두 프로토콜을 투명하게 처리**하도록 구성한다.
- **오디오 포커스**: `ExoPlayer.Builder().setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)`로 위임 — 수동 `AudioManager.requestAudioFocus` 대신 ExoPlayer가 PAUSE/DUCK/RESUME을 자동 처리하는 권장 패턴을 따른다.
- **포그라운드 서비스**: `MediaSessionService`가 재생 중 자동으로 포그라운드 알림(`DefaultMediaNotificationProvider` 또는 커스텀 `MediaNotification.Provider`)을 제공, `onTaskRemoved`에서 정지 정책을 명시적으로 정의(백그라운드 지속 재생 vs 종료).

---

## 5. 백엔드 프록시 시퀀스 (요구사항 2 — 가장 중요)

```mermaid
sequenceDiagram
    participant App as Android App
    participant FN as Cloud Functions (getStreamUrl)
    participant Reg as ParserRegistry (Strategy)
    participant KBS as KbsParser
    participant Inlive as inliveClient

    App->>FN: onCall({channelId, sourceType, stationCode?})
    alt sourceType == "terrestrial"
        FN->>Reg: get(stationCode)
        Reg-->>FN: KbsParser 인스턴스
        FN->>KBS: resolve(channelId)
        KBS->>KBS: KBS 내부 API 호출 + JSON 파싱
        KBS-->>FN: ResolvedStream{url, type:"hls"}
    else sourceType == "music"
        FN->>Inlive: getLiveList()
        Inlive-->>FN: 채널 목록(JSON)
        FN->>FN: channelId로 필터링
    end
    FN-->>App: {streamUrl, streamType, channelName, fetchedAt}
```

## 6. 프록시가 "가장 중요"한 이유

| 이유 | 설명 |
|---|---|
| 스키마 변경 내성 | KBS/MBC/SBS/CPBC가 각기 다른 JSON 경로·평문 포맷을 쓰는데, 방송사가 API를 바꿔도 **Functions만 수정하면 앱 재배포 불필요** |
| 통합 스키마 | 지상파(JSON/평문 다양)와 인라이브(JSON)를 앱 입장에서 동일한 `{streamUrl, streamType}` 형태로 수신 |
| 확장 지점 | 캐싱(예: Firestore/Memory에 TTL 캐시), 레이트리밋, 로깅을 앱 수정 없이 백엔드에서 추가 가능 |
| 클라이언트 단순화 | 방송사별 스크래핑/파싱 로직이 APK 안에 존재하지 않음 → 클라이언트 코드가 얇아지고 유지보수 지점이 한 곳(Functions)으로 집중 |
| 인증 게이트 | `onCall`은 Firebase Auth 컨텍스트를 검증하므로 익명 남용을 방지하기 쉬움 |

---

## 7. 오디오 포커스 정책 요약

| 상황 | ExoPlayer 처리 (`handleAudioFocus=true`) |
|---|---|
| 다른 앱이 짧게 포커스 요청(알림음 등) | `AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK` → 볼륨 감쇠(duck) |
| 다른 앱이 음악 재생 시작 | `AUDIOFOCUS_LOSS_TRANSIENT` → 일시정지, 포커스 반환 시 자동 재개 |
| 전화 수신 등 영구 상실 | `AUDIOFOCUS_LOSS` → 정지, 자동 재개 안 함 |

---

## 8. 요구사항 ↔ 파일 매핑

| 요구사항 | 대응 파일 |
|---|---|
| 1. 다중 소스 탭 UI + 통합 재생 | `app/.../ui/main/MainActivity.kt`, `ChannelPagerAdapter.kt`, `app/.../playback/PlaybackService.kt` |
| 2. 백엔드 프록시 아키텍처 | `functions/src/gateway/getStreamUrl.ts`, `parsers/StationParser.ts`, `KbsParser.ts`, `MbcParser.ts`, `inliveClient.ts` |
| 3. 즐겨찾기 동기화 | `docs/DATA_SCHEMA.md`, `app/.../data/local/*`, `app/.../data/repository/FavoriteRepository.kt` |
| 4. 핵심 샘플 코드 | 위 전체 (Functions 프록시 엔드포인트 + Android 재생 서비스) |
