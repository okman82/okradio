import fetch from "node-fetch";
import { ResolvedStream, StationParser } from "./StationParser";

// channelId -> MBC 내부 channel 파라미터 매핑
const CHANNEL_MAP: Record<string, { param: string; name: string }> = {
  mbc_national_sfm: { param: "sfm", name: "MBC 표준FM" },
  mbc_national_fm4u: { param: "mfm", name: "MBC FM4U" },
  mbc_national_chm: { param: "chm", name: "MBC mini 올댓뮤직" },
};

// MBC 응답은 JSON이 아니라 평문 텍스트 안에 스트림 URL이 그대로 포함된 형태(bsod.kr 방식과 동일)
const STREAM_URL_PATTERN = /(https?:\/\/[^\s"',]+\.m3u8[^\s"',]*)/i;

export class MbcParser implements StationParser {
  readonly stationCode = "mbc";

  async resolve(channelId: string): Promise<ResolvedStream> {
    const channel = CHANNEL_MAP[channelId];
    if (!channel) {
      throw new Error(`Unknown MBC channelId: ${channelId}`);
    }

    const res = await fetch(
      `https://sminiplay.imbc.com/aacplay.ashx?agent=webapp&channel=${channel.param}`
    );
    if (!res.ok) {
      throw new Error(`MBC API responded with ${res.status}`);
    }

    const text = await res.text();
    const match = text.match(STREAM_URL_PATTERN);
    if (!match) {
      throw new Error(`MBC response did not contain a stream URL for ${channelId}`);
    }

    return {
      streamUrl: match[1],
      streamType: "hls",
      channelName: channel.name,
    };
  }
}
