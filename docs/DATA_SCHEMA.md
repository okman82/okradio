# 데이터 스키마 — 즐겨찾기 (Firestore ↔ Room, Offline-first)

## 1. 설계 원칙
- **Firestore = 원격 소스, Room = 로컬 SSOT(단일 진실 공급원, UI가 실제로 구독하는 대상)**
- UI는 항상 Room의 `Flow`를 구독한다. 네트워크가 끊겨도 즐겨찾기 목록이 즉시 보이고, 변경도 즉시 반영된다(낙관적 쓰기).
- Firestore는 백그라운드에서 push(로컬 변경 업로드)/pull(원격 변경 수신, snapshot listener)만 담당.
- 충돌 해결은 **LWW(Last-Write-Wins)** — `updatedAt`(서버 타임스탬프) 최신 값이 이긴다. 포트폴리오 수준에서 충분한 단순함.

## 2. Firestore 스키마

경로: `users/{uid}/favorites/{channelId}`

```jsonc
{
  "channelId": "kbs1fm",              // string, 문서 ID와 동일
  "channelName": "KBS 1FM",           // string
  "sourceType": "terrestrial",        // "terrestrial" | "music"
  "stationCode": "kbs",               // terrestrial일 때만: 파서 라우팅 키
  "streamMetaCache": {                // 마지막으로 확인된 스트림 정보 캐시(선택)
    "streamType": "hls",
    "lastResolvedAt": "2026-09-01T09:00:00Z"
  },
  "addedAt": "2026-08-20T10:00:00Z",  // Firestore Timestamp
  "updatedAt": "2026-09-01T09:00:00Z",// Firestore Timestamp, LWW 기준
  "isDeleted": false                  // 소프트 삭제 (동기화 중 삭제 전파용)
}
```

- 최상위에 `users/{uid}` 문서를 두고 그 서브컬렉션으로 `favorites`를 배치 — Firestore 보안 규칙에서 `request.auth.uid == uid`만 검사하면 되어 규칙이 단순해짐.
- `sourceType`으로 지상파/음악방송을 **단일 컬렉션에서 통합 관리** (요구사항 3: "두 탭의 채널을 단일 Firestore DB에 저장").

### Firestore 보안 규칙 스케치
```
match /users/{uid}/favorites/{channelId} {
  allow read, write: if request.auth != null && request.auth.uid == uid;
}
```

## 3. Room 스키마

```kotlin
@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val channelId: String,
    val channelName: String,
    val sourceType: String,        // "terrestrial" | "music"
    val stationCode: String?,
    val addedAt: Long,             // epoch millis
    val updatedAt: Long,           // epoch millis, LWW 기준
    val isDeleted: Boolean = false,// 소프트 삭제
    val isSynced: Boolean = true   // false면 아직 Firestore에 반영 안 된 로컬 변경(pending)
)
```

- `isSynced = false`인 로우는 WorkManager(또는 백그라운드 코루틴)가 주기적으로 스캔해 Firestore에 push, 성공 시 `isSynced = true`로 갱신.
- `isDeleted`는 로컬에서 즉시 리스트에서 숨기되(UI 쿼리에서 `WHERE isDeleted = 0`), 동기화 완료 후에만 실제 row 삭제 — 오프라인 중 삭제도 유실 없이 전파.

## 4. 동기화 시퀀스

```mermaid
sequenceDiagram
    participant UI
    participant Repo as FavoriteRepository
    participant Room
    participant WM as SyncWorker
    participant FS as Firestore

    UI->>Repo: toggleFavorite(channel)
    Repo->>Room: upsert(FavoriteEntity(isSynced=false))
    Room-->>UI: Flow 즉시 갱신 (낙관적 UI)
    Repo->>WM: enqueue sync (즉시 or 배터리/네트워크 제약)
    WM->>Room: isSynced=false 인 row 조회
    WM->>FS: set(doc, data, merge) 
    FS-->>WM: 성공
    WM->>Room: isSynced=true 갱신

    FS-->>Repo: snapshot listener (다른 기기의 변경)
    Repo->>Room: updatedAt 비교 후 최신이면 upsert
```

## 5. 요구사항 대응
- "두 탭의 채널을 단일 Firestore DB에 즐겨찾기로 저장" → `sourceType` 필드로 구분되는 단일 `favorites` 서브컬렉션
- "로컬 Room DB와 Offline-first로 동기화" → Room이 SSOT, `isSynced`/`isDeleted` 플래그 기반 백그라운드 동기화
