import { HttpsError, onCall } from "firebase-functions/v2/https";
import { parserRegistry } from "./parsers/StationParser";
import { KbsParser } from "./parsers/KbsParser";
import { MbcParser } from "./parsers/MbcParser";
import { BusanMbcParser } from "./parsers/BusanMbcParser";
import { SbsParser } from "./parsers/SbsParser";
import { AfnParser } from "./parsers/AfnParser";
import { resolveInliveChannel } from "./inliveClient";
import { TERRESTRIAL_CATALOG } from "./terrestrialCatalog";

parserRegistry.register(new KbsParser());
parserRegistry.register(new MbcParser());
parserRegistry.register(new BusanMbcParser());
parserRegistry.register(new SbsParser());
parserRegistry.register(new AfnParser());

type SourceType = "terrestrial" | "music";

interface GetStreamUrlRequest {
  channelId: string;
  sourceType: SourceType;
}

interface GetStreamUrlResponse {
  streamUrl: string;
  streamType: string;
  channelName: string;
  fetchedAt: string;
}

/**
 * 앱이 채널 재생 시 호출하는 단일 게이트웨이.
 * 방송사/소스별 파싱 로직을 클라이언트에서 완전히 숨기고 통합 스키마로 응답한다.
 * terrestrial 채널의 라우팅(정적 URL vs 동적 파서)은 클라이언트가 보낸 값이 아니라
 * 서버가 들고 있는 카탈로그(TERRESTRIAL_CATALOG)를 신뢰 소스로 사용한다.
 */
export const getStreamUrl = onCall<GetStreamUrlRequest, Promise<GetStreamUrlResponse>>(
  { region: "asia-northeast3" },
  async (request) => {
    if (!request.auth) {
      throw new HttpsError("unauthenticated", "로그인이 필요합니다.");
    }

    const { channelId, sourceType } = request.data;
    if (!channelId || !sourceType) {
      throw new HttpsError("invalid-argument", "channelId와 sourceType은 필수입니다.");
    }

    try {
      const resolved =
        sourceType === "music"
          ? await resolveInliveChannel(channelId)
          : await resolveTerrestrial(channelId);

      return {
        streamUrl: resolved.streamUrl,
        streamType: resolved.streamType,
        channelName: resolved.channelName,
        fetchedAt: new Date().toISOString(),
      };
    } catch (err) {
      const message = err instanceof Error ? err.message : "알 수 없는 오류";
      throw new HttpsError("unavailable", `스트림 주소를 가져오지 못했습니다: ${message}`);
    }
  }
);

async function resolveTerrestrial(channelId: string) {
  const meta = TERRESTRIAL_CATALOG.find((c) => c.channelId === channelId);
  if (!meta) {
    throw new HttpsError("not-found", `등록되지 않은 채널입니다: ${channelId}`);
  }

  if (meta.staticStreamUrl) {
    return {
      streamUrl: meta.staticStreamUrl,
      streamType: meta.streamType ?? "hls",
      channelName: meta.channelName,
    };
  }

  if (!meta.stationCode) {
    throw new HttpsError("failed-precondition", `채널 설정 오류: ${channelId}`);
  }
  const parser = parserRegistry.get(meta.stationCode);
  if (!parser) {
    throw new HttpsError("not-found", `지원하지 않는 방송사입니다: ${meta.stationCode}`);
  }
  return parser.resolve(channelId);
}
