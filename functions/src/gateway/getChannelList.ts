import { HttpsError, onCall } from "firebase-functions/v2/https";
import { listInliveChannels } from "./inliveClient";
import { TERRESTRIAL_CATALOG } from "./terrestrialCatalog";

type SourceType = "terrestrial" | "music";

interface GetChannelListRequest {
  sourceType: SourceType;
}

interface ChannelListItem {
  channelId: string;
  channelName: string;
  stationCode: string | null;
  imageUrl: string | null;
  description: string | null;
  groupName: string | null; // 지상파만 사용, 음악방송은 항상 null
  region: string | null; // 지상파만 사용, 음악방송은 항상 null
}

/**
 * 탭(지상파/음악방송)이 보여줄 채널 목록을 반환한다.
 * 스트림 URL은 포함하지 않는다 — 재생 시점에 getStreamUrl로 별도 조회(요구사항 2의 프록시 원칙 유지).
 * 지상파는 방송사별 로고 데이터가 없어 imageUrl/description은 항상 null(클라이언트에서 플레이스홀더 처리).
 */
export const getChannelList = onCall<GetChannelListRequest, Promise<ChannelListItem[]>>(
  { region: "asia-northeast3" },
  async (request) => {
    if (!request.auth) {
      throw new HttpsError("unauthenticated", "로그인이 필요합니다.");
    }

    const { sourceType } = request.data;

    if (sourceType === "terrestrial") {
      return TERRESTRIAL_CATALOG.map((c) => ({
        channelId: c.channelId,
        channelName: c.channelName,
        stationCode: c.stationCode ?? null,
        imageUrl: null,
        description: null,
        groupName: c.groupName ?? null,
        region: c.region ?? null,
      }));
    }

    if (sourceType === "music") {
      const channels = await listInliveChannels();
      return channels.map((c) => ({ ...c, stationCode: null, groupName: null, region: null }));
    }

    throw new HttpsError("invalid-argument", `알 수 없는 sourceType: ${sourceType}`);
  }
);
