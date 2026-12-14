import fetch from "node-fetch";
import { ResolvedStream } from "./parsers/StationParser";

// 실제 inLive OpenAPI 응답 필드는 전부 소문자(camelCase 아님)이고,
// 배열은 최상위 "channel" 키에 담겨 온다. (channel/ channelid/ channelname/ pls)
interface InliveLiveListItem {
  channelid: string;
  channelname: string;
  pls: string; // PLS 플레이리스트 주소
  viewimage?: string; // 채널 썸네일
  title?: string; // 방송 제목/설명
}

interface InliveLiveListResponse {
  result: string;
  channel: InliveLiveListItem[];
}

const LIVE_LIST_URL = "https://api.inlive.co.kr/openapi/liveList";

/**
 * 인라이브 공개 OpenAPI 래퍼.
 * 인증이 필요 없는 공개 API이지만, 앱이 직접 호출하지 않고 이 클라이언트를 거치게 하여
 * 응답 스키마 변경/장애를 Functions 레벨에서 흡수한다.
 */
async function fetchLiveList(): Promise<InliveLiveListItem[]> {
  const url = new URL(LIVE_LIST_URL);
  url.searchParams.set("onair", "Y");
  url.searchParams.set("gubun", "A");
  url.searchParams.set("start", "1");
  url.searchParams.set("display", "50");

  const res = await fetch(url.toString());
  if (!res.ok) {
    throw new Error(`inLive API responded with ${res.status}`);
  }

  const body = (await res.json()) as InliveLiveListResponse;
  return body.channel ?? [];
}

/** 채널 탐색(음악방송 탭 목록)용 — 스트림 URL은 노출하지 않고 채널 메타데이터만 반환 */
export async function listInliveChannels(): Promise<
  Array<{ channelId: string; channelName: string; imageUrl: string | null; description: string | null }>
> {
  const list = await fetchLiveList();
  return list.map((item) => ({
    channelId: item.channelid,
    channelName: item.channelname,
    imageUrl: item.viewimage ?? null,
    description: item.title ?? null,
  }));
}

export async function resolveInliveChannel(channelId: string): Promise<ResolvedStream> {
  const list = await fetchLiveList();
  const item = list.find((c) => c.channelid === channelId);
  if (!item) {
    throw new Error(`inLive channel not found or offline: ${channelId}`);
  }

  // inLive는 PLS(플레이리스트 파일) 주소를 반환한다. ExoPlayer가 PLS를 직접 해석하지
  // 못하므로, 클라이언트에 넘기기 전에 서버에서 실제 재생 가능한 스트림 URL을 추출한다.
  const actualStreamUrl = await extractStreamUrlFromPls(item.pls);

  return {
    streamUrl: actualStreamUrl,
    streamType: "icecast",
    channelName: item.channelname,
  };
}

async function extractStreamUrlFromPls(plsUrl: string): Promise<string> {
  const res = await fetch(plsUrl);
  if (!res.ok) {
    throw new Error(`PLS fetch failed with ${res.status}`);
  }
  const text = await res.text();
  // PLS 포맷: "File1=http://..." 라인에 실제 스트림 주소가 담김
  const match = text.match(/^File1=(.+)$/m);
  if (!match) {
    throw new Error("PLS playlist did not contain a File1 entry");
  }
  return match[1].trim();
}
