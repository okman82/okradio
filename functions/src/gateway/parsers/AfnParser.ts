import fetch from "node-fetch";
import { ResolvedStream, StationParser } from "./StationParser";

// AFN(주한미군방송)은 streamtheworld의 XML 기반 로드밸런서 API를 거쳐
// 최종 서버 IP를 받아온 뒤, 그 IP로 직접 raw AAC(ADTS) 스트림 URL을 조립해야 한다.
// HLS/Icecast(MP3)와 컨테이너가 달라 별도 streamType("aac")로 구분한다.
const CHANNEL_MAP: Record<string, { station: string; fallbackHost: string; name: string }> = {
  afn_osan: { station: "AFNP_OSN", fallbackHost: "14613.live.streamtheworld.com", name: "AFN FM Humphreys" },
  afn_daegu: { station: "AFNP_DGU", fallbackHost: "14943.live.streamtheworld.com", name: "AFN FM Daegu" },
  afn_kunsan: { station: "AFNP_KSN", fallbackHost: "21633.live.streamtheworld.com", name: "AFN FM Kunsan" },
};

export class AfnParser implements StationParser {
  readonly stationCode = "afn";

  async resolve(channelId: string): Promise<ResolvedStream> {
    const channel = CHANNEL_MAP[channelId];
    if (!channel) {
      throw new Error(`Unknown AFN channelId: ${channelId}`);
    }

    let host = channel.fallbackHost;
    try {
      const res = await fetch(
        `https://playerservices.streamtheworld.com/api/livestream?station=${channel.station}&transports=http%2Chls&version=1.10`
      );
      const xml = await res.text();
      const ips = [...xml.matchAll(/<ip>(.*?)<\/ip>/g)].map((m) => m[1]);
      if (ips.length > 0) {
        host = ips[ips.length - 1];
      }
    } catch {
      // 로드밸런서 조회 실패 시 fallbackHost로 계속 진행
    }

    return {
      streamUrl: `https://${host}/${channel.station}AAC.aac`,
      streamType: "aac",
      channelName: channel.name,
    };
  }
}
