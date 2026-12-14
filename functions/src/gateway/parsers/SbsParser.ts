import fetch from "node-fetch";
import { ResolvedStream, StationParser } from "./StationParser";

// SBS도 MBC처럼 평문 텍스트 응답 안에 m3u8 URL(+ JWT 토큰)이 그대로 담겨 온다.
// 실제 엔드포인트는 radio.bsod.kr 소스(functions/stream/url/sbs.js)에서 확인.
const CHANNEL_MAP: Record<string, { path: string; name: string }> = {
  sbs_national_lovefm: { path: "lovepc/lovefm", name: "SBS 러브FM" },
  sbs_national_powerfm: { path: "powerpc/powerfm", name: "SBS 파워FM" },
  sbs_national_gorilla: { path: "sbsdmbpc/sbsdmb", name: "SBS 고릴라디오M" },
};

const STREAM_URL_PATTERN = /(https?:\/\/[^\s"',]+\.m3u8[^\s"',]*)/i;

export class SbsParser implements StationParser {
  readonly stationCode = "sbs";

  async resolve(channelId: string): Promise<ResolvedStream> {
    const channel = CHANNEL_MAP[channelId];
    if (!channel) {
      throw new Error(`Unknown SBS channelId: ${channelId}`);
    }

    const res = await fetch(
      `https://apis.sbs.co.kr/play-api/1.0/livestream/${channel.path}?protocol=hls&ssl=Y`
    );
    if (!res.ok) {
      throw new Error(`SBS API responded with ${res.status}`);
    }

    const text = await res.text();
    const match = text.match(STREAM_URL_PATTERN);
    if (!match) {
      throw new Error(`SBS response did not contain a stream URL for ${channelId}`);
    }

    return {
      streamUrl: match[1],
      streamType: "hls",
      channelName: channel.name,
    };
  }
}
