import { ResolvedStream, StationParser } from "./StationParser";

// 부산MBC는 스트림 경로에 "오늘 날짜를 한 글자씩 치환한 코드"가 붙는 특이 케이스라
// 별도 파서로 분리했다. (bsod.kr functions/stream/url/mbc.js의 todayBSMBCdatecode 로직과 동일,
// 실제 계산값으로 curl 검증 완료)
const DATE_DIGIT_MAP: Record<string, string> = {
  "0": "q", "1": "h", "2": "s", "3": "a", "4": "g",
  "5": "b", "6": "j", "7": "c", "8": "p", "9": "d",
};

function todayBusanMbcDateCode(): string {
  const today = new Date(Date.now() + 9 * 60 * 60 * 1000); // KST
  const strDate =
    String(today.getUTCFullYear()).slice(2, 4) +
    String(today.getUTCMonth() + 1).padStart(2, "0") +
    String(today.getUTCDate()).padStart(2, "0");
  return Array.from(strDate).map((c) => DATE_DIGIT_MAP[c] ?? c).join("");
}

const CHANNEL_MAP: Record<string, { path: string; name: string }> = {
  mbc_busan_sfm: { path: "BusanMBC_AM_onairstream", name: "부산MBC 표준FM" },
  mbc_busan_fm4u: { path: "BusanMBC_FM_onairstream", name: "부산MBC FM4U" },
};

export class BusanMbcParser implements StationParser {
  readonly stationCode = "mbc-busan";

  async resolve(channelId: string): Promise<ResolvedStream> {
    const channel = CHANNEL_MAP[channelId];
    if (!channel) {
      throw new Error(`Unknown Busan MBC channelId: ${channelId}`);
    }
    const dateCode = todayBusanMbcDateCode();
    return {
      streamUrl: `https://brook.bsmbc.com/live/${channel.path}.${dateCode}/playlist.m3u8`,
      streamType: "hls",
      channelName: channel.name,
    };
  }
}
