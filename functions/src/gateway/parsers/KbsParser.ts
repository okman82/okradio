import fetch from "node-fetch";
import { ResolvedStream, StationParser } from "./StationParser";

interface KbsLandingResponse {
  channel_item: Array<{
    service_url: string;
    media_type: string;
    channel_code: string;
  }>;
  channelMaster: {
    title: string;
  };
}

// KBS 전국망 채널 코드 (실제 KBS API 검증 완료: cfpwwwapi.kbs.co.kr/api/v1/landing/live/channel_code/{code})
export const KBS_NATIONAL_CHANNELS = [
  { id: "1radio", code: "21", name: "1라디오" },
  { id: "2radio", code: "22", name: "2라디오" },
  { id: "3radio", code: "23", name: "3라디오" },
  { id: "1fm", code: "24", name: "1FM (클래식FM)" },
  { id: "2fm", code: "25", name: "2FM (쿨FM)" },
  { id: "hanminjok", code: "26", name: "한민족방송" },
];

// 지역국마다 실제로 제공하는 채널 조합이 다르다(전부 3종을 주는 게 아니다).
// radio.bsod.kr이 실제 배포하는 지역별 재생목록(.pls)을 직접 받아 대조해서 확인한 조합이다.
// 예전 버전은 18개 지역 전부 "1radio/2radio/1fm" 3종이 있다고 잘못 가정해서 실존하지 않는
// 조합(예: KBS울산 2라디오/음악FM) 14개를 만들어냈었다.
export const KBS_CITIES = [
  { id: "busan", code: "10_", name: "부산", channels: ["1radio", "2radio", "1fm"] },
  { id: "ulsan", code: "11_", name: "울산", channels: ["1radio"] },
  { id: "changwon", code: "20_", name: "창원", channels: ["1radio", "2radio", "1fm"] },
  { id: "jinju", code: "21_", name: "진주", channels: ["1radio"] },
  { id: "daegu", code: "30_", name: "대구", channels: ["1radio", "2radio", "1fm"] },
  { id: "andong", code: "31_", name: "안동", channels: ["1radio"] },
  { id: "pohang", code: "32_", name: "포항", channels: ["1radio"] },
  { id: "gwangju", code: "40_", name: "광주", channels: ["1radio", "2radio", "1fm"] },
  { id: "mokpo", code: "41_", name: "목포", channels: ["1radio", "1fm"] },
  { id: "suncheon", code: "43_", name: "순천", channels: ["1radio"] },
  { id: "jeonju", code: "50_", name: "전주", channels: ["1radio", "2radio", "1fm"] },
  { id: "daejeon", code: "60_", name: "대전", channels: ["1radio", "2radio", "1fm"] },
  { id: "cheongju", code: "70_", name: "청주", channels: ["1radio", "2radio", "1fm"] },
  { id: "chungju", code: "71_", name: "충주", channels: ["1radio", "1fm"] },
  { id: "chuncheon", code: "80_", name: "춘천", channels: ["1radio", "2radio", "1fm"] },
  { id: "gangneung", code: "81_", name: "강릉", channels: ["1radio", "1fm"] },
  { id: "wonju", code: "82_", name: "원주", channels: ["1radio", "1fm"] },
  { id: "jeju", code: "90_", name: "제주", channels: ["1radio", "2radio", "1fm"] },
];

const NATIONAL_CHANNEL_NAME_BY_ID = new Map(KBS_NATIONAL_CHANNELS.map((c) => [c.id, c]));

interface KbsChannelDef {
  channelId: string;
  channelName: string;
  apiCode: string;
}

/** KBS 전국망 6개 + 지역국(도시마다 실제 보유한 조합만) 을 전부 생성한다 */
function buildKbsChannelDefs(): KbsChannelDef[] {
  const defs: KbsChannelDef[] = [];

  for (const ch of KBS_NATIONAL_CHANNELS) {
    defs.push({
      channelId: `kbs_national_${ch.id}`,
      channelName: `KBS ${ch.name}`,
      apiCode: ch.code,
    });
  }

  for (const city of KBS_CITIES) {
    for (const chId of city.channels) {
      const ch = NATIONAL_CHANNEL_NAME_BY_ID.get(chId)!;
      // 지역국은 KBS 자체적으로 "음악FM"(1FM 릴레이)이라는 명칭을 쓴다.
      const label = chId === "1fm" ? "음악FM" : ch.name;
      defs.push({
        channelId: `kbs_${city.id}_${chId}`,
        channelName: `KBS${city.name} ${label}`,
        apiCode: `${city.code}${ch.code}`,
      });
    }
  }

  return defs;
}

export const KBS_CHANNEL_DEFS = buildKbsChannelDefs();

const CODE_BY_CHANNEL_ID = new Map(KBS_CHANNEL_DEFS.map((d) => [d.channelId, d.apiCode]));

export class KbsParser implements StationParser {
  readonly stationCode = "kbs";

  async resolve(channelId: string): Promise<ResolvedStream> {
    const code = CODE_BY_CHANNEL_ID.get(channelId);
    if (!code) {
      throw new Error(`Unknown KBS channelId: ${channelId}`);
    }

    const res = await fetch(
      `https://cfpwwwapi.kbs.co.kr/api/v1/landing/live/channel_code/${code}`
    );
    if (!res.ok) {
      throw new Error(`KBS API responded with ${res.status}`);
    }

    const body = (await res.json()) as KbsLandingResponse;
    const item =
      body.channel_item?.find((i) => i.media_type === "radio") ??
      body.channel_item?.[0];
    if (!item?.service_url) {
      throw new Error(`KBS response missing service_url for ${channelId}`);
    }

    return {
      streamUrl: item.service_url,
      streamType: "hls",
      channelName: body.channelMaster?.title ?? channelId,
    };
  }
}
