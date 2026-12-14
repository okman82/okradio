import { StreamType } from "./parsers/StationParser";
import { KBS_CHANNEL_DEFS } from "./parsers/KbsParser";

/**
 * 지상파 채널 카탈로그. 두 종류로 나뉜다:
 * - stationCode가 있는 항목: 방송사 API를 매번 호출해 스트림 URL을 새로 받아야 하는 "동적" 채널.
 *   parserRegistry에서 stationCode로 해당 StationParser를 찾아 resolve()한다.
 * - staticStreamUrl이 있는 항목: 방송사가 고정된 스트림 주소를 그대로 서비스하는 "정적" 채널.
 *   API 호출 없이 이 주소를 그대로 반환한다.
 * 출처: KBS/MBC/SBS는 각 방송사 공식 API 직접 검증, 그 외 다수는 radio.bsod.kr
 * (github.com/BSofDeath/radio.bsod.kr) 소스의 고정 스트림 주소를 참고했다.
 */
export interface TerrestrialChannelMeta {
  channelId: string;
  channelName: string;
  stationCode?: string;
  staticStreamUrl?: string;
  streamType?: StreamType; // staticStreamUrl일 때만 사용, 기본값 "hls"
  groupName?: string; // 지상파 탭에서 방송사별로 묶어 보여주는 데 쓴다 (radio.bsod.kr 스타일)
  region?: string; // 지역 필터용 9개 권역 중 하나. radio.bsod.kr의 지역별 재생목록(.pls)을 실제로 대조해 확정했다.
}

// 지역 필터 드롭다운에 쓰는 9개 권역. 순서 그대로 드롭다운에 노출된다.
export const REGIONS = [
  "수도권",
  "부산·울산·경남",
  "대구·경북",
  "광주·전남",
  "전북",
  "대전·세종·충남",
  "충북",
  "강원",
  "제주",
] as const;

/** 배열 전체에 같은 groupName을 붙여준다. 채널 하나하나에 반복해서 적지 않기 위한 헬퍼. */
function withGroup(channels: TerrestrialChannelMeta[], groupName: string): TerrestrialChannelMeta[] {
  return channels.map((c) => ({ ...c, groupName }));
}

/**
 * channelId → 권역 매핑표. radio.bsod.kr이 실제 배포하는 지역별 재생목록(seoul.pls, busan.pls,
 * daegu.pls, gwangju.pls, jeonbuk.pls, daejeon.pls, chungbuk.pls, gangwon.pls, jeju.pls)을
 * 직접 받아 어느 채널이 어느 지역 목록에 들어있는지 대조해서 만든 것이라 추정이 섞여있지 않다.
 * (전국망 채널은 seoul.pls에 실려 있으므로 "수도권"으로 처리)
 */
const REGION_BY_CHANNEL_ID: Record<string, string> = {
  // KBS 전국망
  kbs_national_1radio: "수도권", kbs_national_2radio: "수도권", kbs_national_3radio: "수도권",
  kbs_national_1fm: "수도권", kbs_national_2fm: "수도권", kbs_national_hanminjok: "수도권",
  // KBS 지역국
  kbs_busan_1radio: "부산·울산·경남", kbs_busan_2radio: "부산·울산·경남", kbs_busan_1fm: "부산·울산·경남",
  kbs_ulsan_1radio: "부산·울산·경남",
  kbs_changwon_1radio: "부산·울산·경남", kbs_changwon_2radio: "부산·울산·경남", kbs_changwon_1fm: "부산·울산·경남",
  kbs_jinju_1radio: "부산·울산·경남",
  kbs_daegu_1radio: "대구·경북", kbs_daegu_2radio: "대구·경북", kbs_daegu_1fm: "대구·경북",
  kbs_andong_1radio: "대구·경북",
  kbs_pohang_1radio: "대구·경북",
  kbs_gwangju_1radio: "광주·전남", kbs_gwangju_2radio: "광주·전남", kbs_gwangju_1fm: "광주·전남",
  kbs_mokpo_1radio: "광주·전남", kbs_mokpo_1fm: "광주·전남",
  kbs_suncheon_1radio: "광주·전남",
  kbs_jeonju_1radio: "전북", kbs_jeonju_2radio: "전북", kbs_jeonju_1fm: "전북",
  kbs_daejeon_1radio: "대전·세종·충남", kbs_daejeon_2radio: "대전·세종·충남", kbs_daejeon_1fm: "대전·세종·충남",
  kbs_cheongju_1radio: "충북", kbs_cheongju_2radio: "충북", kbs_cheongju_1fm: "충북",
  kbs_chungju_1radio: "충북", kbs_chungju_1fm: "충북",
  kbs_chuncheon_1radio: "강원", kbs_chuncheon_2radio: "강원", kbs_chuncheon_1fm: "강원",
  kbs_gangneung_1radio: "강원", kbs_gangneung_1fm: "강원",
  kbs_wonju_1radio: "강원", kbs_wonju_1fm: "강원",
  kbs_jeju_1radio: "제주", kbs_jeju_2radio: "제주", kbs_jeju_1fm: "제주",

  // MBC
  mbc_national_sfm: "수도권", mbc_national_fm4u: "수도권", mbc_national_chm: "수도권",
  mbc_busan_sfm: "부산·울산·경남", mbc_busan_fm4u: "부산·울산·경남",
  mbc_ulsan_sfm: "부산·울산·경남", mbc_ulsan_fm4u: "부산·울산·경남",
  mbc_changwon_sfm: "부산·울산·경남", mbc_changwon_fm4u: "부산·울산·경남",
  mbc_daegu_sfm: "대구·경북", mbc_daegu_fm4u: "대구·경북",
  mbc_andong_sfm: "대구·경북", mbc_andong_fm4u: "대구·경북",
  mbc_pohang_sfm: "대구·경북", mbc_pohang_fm4u: "대구·경북",
  mbc_gwangju_sfm: "광주·전남", mbc_gwangju_fm4u: "광주·전남",
  mbc_mokpo_sfm: "광주·전남", mbc_mokpo_fm4u: "광주·전남",
  mbc_yeosu_sfm: "광주·전남", mbc_yeosu_fm4u: "광주·전남",
  mbc_jeonju_sfm: "전북", mbc_jeonju_fm4u: "전북",
  mbc_daejeon_sfm: "대전·세종·충남", mbc_daejeon_fm4u: "대전·세종·충남",
  mbc_cheongju_sfm: "충북", mbc_cheongju_fm4u: "충북",
  mbc_chuncheon_sfm: "강원", mbc_chuncheon_fm4u: "강원",
  mbc_wonju_sfm: "강원", mbc_wonju_fm4u: "강원",
  mbc_gangneung_sfm: "강원", mbc_gangneung_fm4u: "강원",
  mbc_jeju_sfm: "제주", mbc_jeju_fm4u: "제주",

  // SBS
  sbs_national_lovefm: "수도권", sbs_national_powerfm: "수도권", sbs_national_gorilla: "수도권",
  sbs_busan_lovefm: "부산·울산·경남", sbs_busan_powerfm: "부산·울산·경남",
  sbs_ulsan_powerfm: "부산·울산·경남",
  sbs_daegu_powerfm: "대구·경북",
  sbs_gwangju_powerfm: "광주·전남",
  sbs_jeonju_powerfm: "전북",
  sbs_daejeon_powerfm: "대전·세종·충남",
  sbs_cheongju_powerfm: "충북",
  sbs_chuncheon_powerfm: "강원",
  sbs_jeju_powerfm: "제주",

  // CBS
  cbs_national_sfm: "수도권", cbs_national_mfm: "수도권", cbs_national_joy4u: "수도권",
  cbs_busan_sfm: "부산·울산·경남", cbs_busan_mfm: "부산·울산·경남",
  cbs_ulsan_sfm: "부산·울산·경남", cbs_gyeongnam_sfm: "부산·울산·경남",
  cbs_daegu_sfm: "대구·경북", cbs_daegu_mfm: "대구·경북", cbs_pohang_sfm: "대구·경북",
  cbs_gwangju_sfm: "광주·전남", cbs_gwangju_mfm: "광주·전남", cbs_jeonnam_sfm: "광주·전남",
  cbs_jeonbuk_sfm: "전북",
  cbs_daejeon_sfm: "대전·세종·충남",
  cbs_cheongju_sfm: "충북",
  cbs_chuncheon_sfm: "강원", cbs_youngdong_sfm: "강원",
  cbs_jeju_sfm: "제주",

  // CPBC
  cpbc_national: "수도권", cpbc_busan: "부산·울산·경남", cpbc_daegu: "대구·경북", cpbc_gwangju: "광주·전남",

  // FEBC
  febc_seoul: "수도권",
  febc_busan: "부산·울산·경남", febc_ulsan: "부산·울산·경남", febc_changwon: "부산·울산·경남",
  febc_daegu: "대구·경북", febc_pohang: "대구·경북",
  febc_gwangju: "광주·전남", febc_mokpo: "광주·전남", febc_jeonnam: "광주·전남",
  febc_jeonbuk: "전북",
  febc_daejeon: "대전·세종·충남",
  febc_gangwon: "강원",
  febc_jeju: "제주",

  // BBS
  bbs_seoul: "수도권", bbs_busan: "부산·울산·경남", bbs_daegu: "대구·경북",
  bbs_gwangju: "광주·전남", bbs_jeju: "제주",

  // TBN
  tbn_gyeongin: "수도권",
  tbn_busan: "부산·울산·경남", tbn_ulsan: "부산·울산·경남", tbn_gyeongnam: "부산·울산·경남",
  tbn_daegu: "대구·경북", tbn_gyeongbuk: "대구·경북",
  tbn_gwangju: "광주·전남",
  tbn_jeonbuk: "전북",
  tbn_daejeon: "대전·세종·충남", tbn_chungnam: "대전·세종·충남",
  tbn_chungbuk: "충북",
  tbn_gangwon: "강원",
  tbn_jeju: "제주",

  // TBS
  tbs_fm: "수도권", tbs_efm: "수도권",

  // WBS
  wbs_seoul: "수도권", wbs_busan: "부산·울산·경남", wbs_daegu: "대구·경북",
  wbs_gwangju: "광주·전남", wbs_jeonbuk: "전북",

  // EBS (전국망)
  ebs_fm: "수도권", ebs_bandi: "수도권",

  // 국악방송
  kugak_seoul: "수도권", kugak_gwangju: "광주·전남", kugak_daejeon: "대전·세종·충남",

  // 기타
  ytn_radio: "수도권", ifm_gyeongin: "수도권", obs_radio: "수도권",
  kookbang_fm: "수도권", arirang_radio: "수도권",
  befm_busan: "부산·울산·경남", ggn_gwangju: "광주·전남",

  // AFN
  afn_osan: "수도권", afn_daegu: "대구·경북", afn_kunsan: "전북",

  // 지역 공동체 라디오
  community_gwanak: "수도권", community_mapo: "수도권", community_seongnam: "수도권",
  community_seodaemun: "수도권", community_suwon: "수도권", community_guri: "수도권",
  community_danwon: "수도권",
  community_uri: "부산·울산·경남", community_namhae: "부산·울산·경남",
  community_seongseo: "대구·경북", community_daegudong: "대구·경북", community_yeongju: "대구·경북",
  community_seongju: "대구·경북", community_sangju: "대구·경북",
  community_gwangju: "광주·전남", community_gbs: "광주·전남", community_suncheon: "광주·전남",
  community_jeonju: "전북",
  community_geumgang: "대전·세종·충남", community_sejong: "대전·세종·충남", community_hanbat: "대전·세종·충남",
  community_okcheon: "충북",
  community_taebaek: "강원",
};

/** 카탈로그 전체에 REGION_BY_CHANNEL_ID를 적용한다. 매핑이 없으면 region은 그냥 비워둔다. */
function withRegions(channels: TerrestrialChannelMeta[]): TerrestrialChannelMeta[] {
  return channels.map((c) => ({ ...c, region: REGION_BY_CHANNEL_ID[c.channelId] }));
}

function staticChannel(
  channelId: string,
  channelName: string,
  staticStreamUrl: string,
  streamType: StreamType = "hls"
): TerrestrialChannelMeta {
  return { channelId, channelName, staticStreamUrl, streamType };
}

// ---------- KBS (전국망 6 + 지역국 54, 전부 동적 API) ----------
const KBS_CHANNELS: TerrestrialChannelMeta[] = KBS_CHANNEL_DEFS.map((d) => ({
  channelId: d.channelId,
  channelName: d.channelName,
  stationCode: "kbs",
}));

// ---------- MBC ----------
const MBC_NATIONAL_DYNAMIC: TerrestrialChannelMeta[] = [
  { channelId: "mbc_national_sfm", channelName: "MBC 표준FM", stationCode: "mbc" },
  { channelId: "mbc_national_fm4u", channelName: "MBC FM4U", stationCode: "mbc" },
  { channelId: "mbc_national_chm", channelName: "MBC mini 올댓뮤직", stationCode: "mbc" },
];

const MBC_BUSAN_DYNAMIC: TerrestrialChannelMeta[] = [
  { channelId: "mbc_busan_sfm", channelName: "부산MBC 표준FM", stationCode: "mbc-busan" },
  { channelId: "mbc_busan_fm4u", channelName: "부산MBC FM4U", stationCode: "mbc-busan" },
];

const MBC_REGIONAL_STATIC: TerrestrialChannelMeta[] = [
  staticChannel("mbc_ulsan_sfm", "울산MBC 표준FM", "https://5ddfd163bd00d.streamlock.net/STDFM/STDFM/playlist.m3u8"),
  staticChannel("mbc_ulsan_fm4u", "울산MBC FM4U", "https://5ddfd163bd00d.streamlock.net/FM4U/FM4U/playlist.m3u8"),
  staticChannel("mbc_changwon_sfm", "MBC경남 표준FM", "https://wowza.mbcgn.kr/MBCFM/TV2.stream/playlist.m3u8"),
  staticChannel("mbc_changwon_fm4u", "MBC경남 FM4U", "https://wowza.mbcgn.kr/MBCFM4U/TV3.stream/playlist.m3u8"),
  staticChannel("mbc_daegu_sfm", "대구MBC 표준FM", "https://5ee1ec6f32118.streamlock.net/amradio/am/playlist.m3u8"),
  staticChannel("mbc_daegu_fm4u", "대구MBC FM4U", "https://5ee1ec6f32118.streamlock.net/fmradio/fm/playlist.m3u8"),
  staticChannel("mbc_andong_sfm", "안동MBC 표준FM", "https://live.andongmbc.co.kr/live/amlive/playlist.m3u8"),
  staticChannel("mbc_andong_fm4u", "안동MBC FM4U", "https://live.andongmbc.co.kr/live/fmlive/playlist.m3u8"),
  staticChannel("mbc_pohang_sfm", "포항MBC 표준FM", "http://stream.yubinet.com:1935/live/_definst_/Radio_Am/playlist.m3u8"),
  staticChannel("mbc_pohang_fm4u", "포항MBC FM4U", "http://stream.yubinet.com:1935/live/_definst_/Radio_Fm/playlist.m3u8"),
  staticChannel("mbc_gwangju_sfm", "광주MBC 표준FM", "https://media.kjmbc.co.kr/hls/amlive/GWANGJU-MBC-AM/playlist.m3u8"),
  staticChannel("mbc_gwangju_fm4u", "광주MBC FM4U", "https://media.kjmbc.co.kr/hls/fmlive/GWANGJU-MBC-FM/playlist.m3u8"),
  staticChannel("mbc_mokpo_sfm", "목포MBC 표준FM", "https://vod.mpmbc.co.kr/live/encoder-am/playlist.m3u8"),
  staticChannel("mbc_mokpo_fm4u", "목포MBC FM4U", "https://vod.mpmbc.co.kr/live/encoder-fm/playlist.m3u8"),
  staticChannel("mbc_yeosu_sfm", "여수MBC 표준FM", "https://5c3639aa99149.streamlock.net/%ED%91%9C%EC%A4%80FM/%ED%91%9C%EC%A4%80FM/playlist.m3u8"),
  staticChannel("mbc_yeosu_fm4u", "여수MBC FM4U", "https://5c3639aa99149.streamlock.net/FM4U/FM4U/playlist.m3u8"),
  staticChannel("mbc_jeonju_sfm", "전주MBC 표준FM", "https://5ee9633b25727.streamlock.net/jmbc_sfm/myStream/playlist.m3u8"),
  staticChannel("mbc_jeonju_fm4u", "전주MBC FM4U", "https://5ee9633b25727.streamlock.net/jmbc_fm4u/myStream/playlist.m3u8"),
  staticChannel("mbc_daejeon_sfm", "대전MBC 표준FM", "https://ns1.tjmbc.co.kr/live_am/live_am.stream/playlist.m3u8"),
  staticChannel("mbc_daejeon_fm4u", "대전MBC FM4U", "https://ns1.tjmbc.co.kr/live_fm/live_fm.stream/playlist.m3u8"),
  staticChannel("mbc_cheongju_sfm", "MBC충북 표준FM", "https://mbccbp.coreit.co.kr/radio_stfm/myStream.sdp/playlist.m3u8"),
  staticChannel("mbc_cheongju_fm4u", "MBC충북 FM4U", "https://mbccbp.coreit.co.kr/radio_fm/myStream.sdp/playlist.m3u8"),
  staticChannel("mbc_chuncheon_sfm", "춘천MBC 표준FM", "https://stream.chmbc.co.kr/radio1/fm1_aac/playlist.m3u8"),
  staticChannel("mbc_chuncheon_fm4u", "춘천MBC FM4U", "https://stream.chmbc.co.kr/live_radio2/fm1/playlist.m3u8"),
  staticChannel("mbc_wonju_sfm", "원주MBC 표준FM", "http://live.wjmbc.co.kr:1935/fm2/fm2/playlist.m3u8"),
  staticChannel("mbc_wonju_fm4u", "원주MBC FM4U", "http://live.wjmbc.co.kr:1935/fm989/fm989/playlist.m3u8"),
  staticChannel("mbc_gangneung_sfm", "MBC강원영동 표준FM", "http://123.254.72.24:1935/amlive/livestream/playlist.m3u8"),
  staticChannel("mbc_gangneung_fm4u", "MBC강원영동 FM4U", "http://123.254.72.24:1935/fmlive/livestream/playlist.m3u8"),
  staticChannel("mbc_jeju_sfm", "제주MBC 표준FM", "https://onairfm.jejumbc.com/hls/onairfmjejumbc/index.m3u8"),
  staticChannel("mbc_jeju_fm4u", "제주MBC FM4U", "https://onairsfm.jejumbc.com/hls/onairsfmjejumbc/1_2/index.m3u8"),
];

// ---------- SBS ----------
const SBS_NATIONAL_DYNAMIC: TerrestrialChannelMeta[] = [
  { channelId: "sbs_national_lovefm", channelName: "SBS 러브FM", stationCode: "sbs" },
  { channelId: "sbs_national_powerfm", channelName: "SBS 파워FM", stationCode: "sbs" },
  { channelId: "sbs_national_gorilla", channelName: "SBS 고릴라디오M", stationCode: "sbs" },
];

const SBS_REGIONAL_STATIC: TerrestrialChannelMeta[] = [
  staticChannel("sbs_busan_lovefm", "KNN 러브FM", "https://stream1.knn.co.kr/hls/b3y26uu6471k8tes9w7h_lfm/index.m3u8"),
  staticChannel("sbs_busan_powerfm", "KNN 파워FM", "https://stream1.knn.co.kr/hls/lb9ezl87d37uu0vy65bb_pfm/index.m3u8"),
  staticChannel("sbs_ulsan_powerfm", "UBC 그린FM", "https://stream.ubc.co.kr/hls/ubcfmstream/index.m3u8"),
  staticChannel("sbs_daegu_powerfm", "TBC 드림FM", "http://203.251.91.122:1935/on-air-Backup/fm/playlist.m3u8"),
  staticChannel("sbs_gwangju_powerfm", "KBC 마이FM", "https://vod.ikbc.co.kr/KBCFM/kbcra_aac/playlist.m3u8"),
  staticChannel("sbs_jeonju_powerfm", "JTV 매직FM", "http://61.85.197.53:1935/jtv_radio/myStream/playlist.m3u8"),
  staticChannel("sbs_daejeon_powerfm", "TJB 파워FM", "https://vod.tjb.co.kr/radiolive/_definst_/radio_64k/playlist.m3u8"),
  staticChannel("sbs_cheongju_powerfm", "CJB 조이FM", "https://wowza1.cjb.co.kr/live/cjbradio/playlist.m3u8"),
  staticChannel("sbs_chuncheon_powerfm", "G1 프레쉬FM", "http://61.82.49.4:1935/fm/_definst_/myStream/playlist.m3u8"),
  staticChannel("sbs_jeju_powerfm", "JIBS 뉴파워FM", "http://123.140.197.22/stream/2/play.m3u8"),
];

// ---------- CBS ----------
const CBS_CHANNELS: TerrestrialChannelMeta[] = [
  staticChannel("cbs_national_sfm", "CBS 표준FM", "https://m-aac.cbs.co.kr/mweb_cbs981/_definst_/cbs981.stream/playlist.m3u8"),
  staticChannel("cbs_busan_sfm", "부산CBS 표준FM", "https://m-aac.cbs.co.kr/busan939/_definst_/busan939.stream/playlist.m3u8"),
  staticChannel("cbs_ulsan_sfm", "울산CBS 표준FM", "https://m-aac.cbs.co.kr/ulsan/_definst_/ulsan.stream/playlist.m3u8"),
  staticChannel("cbs_gyeongnam_sfm", "경남CBS 표준FM", "https://m-aac.cbs.co.kr/gyeongnam/_definst_/gyeongnam.stream/playlist.m3u8"),
  staticChannel("cbs_daegu_sfm", "대구CBS 표준FM", "https://m-aac.cbs.co.kr/daegu/_definst_/daegu.stream/playlist.m3u8"),
  staticChannel("cbs_pohang_sfm", "포항CBS 표준FM", "https://m-aac.cbs.co.kr/pohang/_definst_/pohang.stream/playlist.m3u8"),
  staticChannel("cbs_gwangju_sfm", "광주CBS 표준FM", "https://m-aac.cbs.co.kr/gwangju/_definst_/gwangju.stream/playlist.m3u8"),
  staticChannel("cbs_jeonnam_sfm", "전남CBS 표준FM", "https://m-aac.cbs.co.kr/jeonnam/_definst_/jeonnam.stream/playlist.m3u8"),
  staticChannel("cbs_jeonbuk_sfm", "전북CBS 표준FM", "https://m-aac.cbs.co.kr/jeonbuk/_definst_/jeonbuk.stream/playlist.m3u8"),
  staticChannel("cbs_daejeon_sfm", "대전CBS 표준FM", "https://m-aac.cbs.co.kr/daejeon/_definst_/daejeon.stream/playlist.m3u8"),
  staticChannel("cbs_cheongju_sfm", "청주CBS 표준FM", "https://m-aac.cbs.co.kr/cheongju/_definst_/cheongju.stream/playlist.m3u8"),
  staticChannel("cbs_chuncheon_sfm", "춘천CBS 표준FM", "https://m-aac.cbs.co.kr/chuncheon/_definst_/chuncheon.stream/playlist.m3u8"),
  staticChannel("cbs_youngdong_sfm", "강원영동CBS 표준FM", "https://m-aac.cbs.co.kr/youngdong/_definst_/youngdong.stream/playlist.m3u8"),
  staticChannel("cbs_jeju_sfm", "제주CBS 표준FM", "https://m-aac.cbs.co.kr/jeju/_definst_/jeju.stream/playlist.m3u8"),
  staticChannel("cbs_national_mfm", "CBS 음악FM", "https://m-aac.cbs.co.kr/mweb_cbs939/_definst_/cbs939.stream/playlist.m3u8"),
  staticChannel("cbs_busan_mfm", "부산CBS 음악FM", "https://m-aac.cbs.co.kr/busan981/_definst_/busan981.stream/playlist.m3u8"),
  staticChannel("cbs_daegu_mfm", "대구CBS 음악FM", "https://m-aac.cbs.co.kr/daegu939/_definst_/daegu939.stream/playlist.m3u8"),
  staticChannel("cbs_gwangju_mfm", "광주CBS 음악FM", "https://m-aac.cbs.co.kr/gwangju939/_definst_/gwangju939.stream/playlist.m3u8"),
  staticChannel("cbs_national_joy4u", "CBS JOY4U", "https://m-aac.cbs.co.kr/mweb_cbscmc/_definst_/cbscmc.stream/playlist.m3u8"),
];

// ---------- CPBC ----------
const CPBC_CHANNELS: TerrestrialChannelMeta[] = [
  staticChannel("cpbc_national", "CPBC 가톨릭평화방송", "http://onair1.cpbc.co.kr:1935/live/_definst_/Instreamer.stream_aac/playlist.m3u8"),
  staticChannel("cpbc_busan", "CPBC 부산가톨릭평화방송", "http://pbcradio.dynamicsmart.com:1935/radio/bscpbc-radio/index.m3u8"),
  staticChannel("cpbc_daegu", "CPBC 대구가톨릭평화방송", "http://live.dgcpbc.co.kr/dgcpbclive/livestream/playlist.m3u8"),
  staticChannel("cpbc_gwangju", "CPBC 광주가톨릭평화방송", "http://pbcradio.dynamicsmart.com:1935/radio/kjpbc2/index.m3u8"),
];

// ---------- FEBC 극동방송 ----------
const FEBC_CHANNELS: TerrestrialChannelMeta[] = [
  staticChannel("febc_seoul", "FEBC 서울극동방송", "http://mlive2.febc.net:1935/live/seoulfm/playlist.m3u8"),
  staticChannel("febc_busan", "FEBC 부산극동방송", "http://mlive2.febc.net:1935/live/bsfebc/playlist.m3u8"),
  staticChannel("febc_ulsan", "FEBC 울산극동방송", "http://mlive2.febc.net:1935/live/uslive/playlist.m3u8"),
  staticChannel("febc_changwon", "FEBC 창원극동방송", "http://mlive2.febc.net:1935/live/cwlive/playlist.m3u8"),
  staticChannel("febc_daegu", "FEBC 대구극동방송", "https://mlive3.febc.net/live5/daegulive/playlist.m3u8"),
  staticChannel("febc_pohang", "FEBC 포항극동방송", "http://mlive2.febc.net:1935/live/phlive/playlist.m3u8"),
  staticChannel("febc_gwangju", "FEBC 광주극동방송", "http://mlive2.febc.net:1935/live/gjlive/playlist.m3u8"),
  staticChannel("febc_mokpo", "FEBC 목포극동방송", "https://mlive3.febc.net/live5/mplive/playlist.m3u8"),
  staticChannel("febc_jeonnam", "FEBC 전남동부극동방송", "http://mlive2.febc.net:1935/live/jndblive/playlist.m3u8"),
  staticChannel("febc_jeonbuk", "FEBC 전북극동방송", "http://mlive2.febc.net:1935/live/jblive/playlist.m3u8"),
  staticChannel("febc_daejeon", "FEBC 대전극동방송", "http://mlive2.febc.net:1935/live/djlive/playlist.m3u8"),
  staticChannel("febc_gangwon", "FEBC 강원극동방송", "https://mlive3.febc.net/live5/ydlive/playlist.m3u8"),
  staticChannel("febc_jeju", "FEBC 제주극동방송", "http://mlive2.febc.net:1935/live/jejufm/playlist.m3u8"),
];

// ---------- BBS 불교방송 ----------
const BBS_CHANNELS: TerrestrialChannelMeta[] = [
  staticChannel("bbs_seoul", "BBS 서울불교방송", "https://bbslive.clouducs.com/bbsradio-mlive/radio.stream/playlist.m3u8"),
  staticChannel("bbs_busan", "BBS 부산불교방송", "http://live.cdn.smilecdn.com:1935/bbsfm_live/live.sdp/playlist.m3u8"),
  staticChannel("bbs_daegu", "BBS 대구불교방송", "https://bbslive.goldenday.kr:446/hls/dgbbs.m3u8"),
  staticChannel("bbs_gwangju", "BBS 광주불교방송", "http://live.cdn.smilecdn.com:1935/kjbbs1_live/live/playlist.m3u8"),
  staticChannel("bbs_jeju", "BBS 제주불교방송", "http://kdbmobile.clouducs.com:1935/jeju/jeju.stream_aac/playlist.m3u8"),
];

// ---------- TBN 교통방송 ----------
const TBN_CHANNELS: TerrestrialChannelMeta[] = [
  staticChannel("tbn_gyeongin", "TBN 경인교통방송", "https://5cc6beb04faf6.streamlock.net/gyeongin/myStream/playlist.m3u8"),
  staticChannel("tbn_busan", "TBN 부산교통방송", "https://5cc6beb04faf6.streamlock.net/busan/myStream/playlist.m3u8"),
  staticChannel("tbn_ulsan", "TBN 울산교통방송", "https://5cc6beb04faf6.streamlock.net/ulsan/myStream/playlist.m3u8"),
  staticChannel("tbn_gyeongnam", "TBN 경남교통방송", "https://5cc6beb04faf6.streamlock.net/gyeongnam/myStream/playlist.m3u8"),
  staticChannel("tbn_daegu", "TBN 대구교통방송", "https://5cc6beb04faf6.streamlock.net/daegu/myStream/playlist.m3u8"),
  staticChannel("tbn_gyeongbuk", "TBN 경북교통방송", "https://5cc6beb04faf6.streamlock.net/kyungbuk/myStream/playlist.m3u8"),
  staticChannel("tbn_gwangju", "TBN 광주교통방송", "https://5cc6beb04faf6.streamlock.net/gwangju/myStream/playlist.m3u8"),
  staticChannel("tbn_jeonbuk", "TBN 전북교통방송", "https://5cc6beb04faf6.streamlock.net/jeonbuk/myStream/playlist.m3u8"),
  staticChannel("tbn_daejeon", "TBN 대전교통방송", "https://5cc6beb04faf6.streamlock.net/daejeon/myStream/playlist.m3u8"),
  staticChannel("tbn_chungbuk", "TBN 충북교통방송", "https://5cc6beb04faf6.streamlock.net/chungbuk/myStream/playlist.m3u8"),
  staticChannel("tbn_chungnam", "TBN 충남교통방송", "https://5cc6beb04faf6.streamlock.net/chungnam/myStream/playlist.m3u8"),
  staticChannel("tbn_gangwon", "TBN 강원교통방송", "https://5cc6beb04faf6.streamlock.net/gangwon/myStream/playlist.m3u8"),
  // 참고: bsod.kr 원본 소스에는 이 항목 이름이 "TBN 경인교통방송"으로 잘못 붙어있으나
  // URL 경로(/jeju/)와 실제로는 제주 지역국이라 이름을 바로잡았다.
  staticChannel("tbn_jeju", "TBN 제주교통방송", "https://5cc6beb04faf6.streamlock.net/jeju/myStream/playlist.m3u8"),
];

// ---------- TBS ----------
const TBS_CHANNELS: TerrestrialChannelMeta[] = [
  staticChannel("tbs_fm", "TBS FM", "https://cdnfm.tbs.seoul.kr/tbs/_definst_/tbs_fm_web_360.smil/playlist.m3u8"),
  staticChannel("tbs_efm", "TBS eFM", "https://cdnefm.tbs.seoul.kr/tbs/_definst_/tbs_efm_web_360.smil/playlist.m3u8"),
];

// ---------- WBS 원음방송 (Icecast/MP3 직송, curl로 Content-Type: audio/mpeg 확인) ----------
const WBS_CHANNELS: TerrestrialChannelMeta[] = [
  staticChannel("wbs_seoul", "WBS 서울원음방송", "https://wbsradio.kr/wbs-seoul", "icecast"),
  staticChannel("wbs_busan", "WBS 부산원음방송", "https://wbsradio2.kr/wbs-b", "icecast"),
  staticChannel("wbs_daegu", "WBS 대구원음방송", "https://wbsradio2.kr/wbs-d", "icecast"),
  staticChannel("wbs_gwangju", "WBS 광주원음방송", "https://wbsradio2.kr/wbs-g", "icecast"),
  staticChannel("wbs_jeonbuk", "WBS 전북원음방송", "https://wbsradio2.kr/wbs-j", "icecast"),
];

// ---------- EBS ----------
const EBS_CHANNELS: TerrestrialChannelMeta[] = [
  staticChannel("ebs_fm", "EBS FM", "https://ebsonair.ebs.co.kr/fmradiofamilypc/familypc1m/playlist.m3u8"),
  staticChannel("ebs_bandi", "EBS 반디 외국어 전문", "https://ebsonair.ebs.co.kr/cloud1/iradio/playlist.m3u8"),
];

// ---------- 국악방송 ----------
const KUGAK_CHANNELS: TerrestrialChannelMeta[] = [
  staticChannel("kugak_seoul", "국악방송", "https://mgugaklive.nowcdn.co.kr/gugakradio/gugakradio.stream/playlist.m3u8"),
  staticChannel("kugak_gwangju", "광주국악방송", "https://mgugaklive.nowcdn.co.kr/gugakgwangju/Glive.stream/playlist.m3u8"),
  staticChannel("kugak_daejeon", "대전국악방송", "https://mgugaklive.nowcdn.co.kr/gugakdaejeon/Daejeonradio.stream/playlist.m3u8"),
];

// ---------- 기타 (YTN/iFM/OBS/국방FM/Arirang/BEFM/GGN) ----------
const MISC_CHANNELS: TerrestrialChannelMeta[] = [
  staticChannel("ytn_radio", "YTN 라디오", "https://radiolive.ytn.co.kr/radio/_definst_/20211118_fmlive/playlist.m3u8"),
  staticChannel("ifm_gyeongin", "iFM 경인방송", "https://stream.ifm.kr/live/aod1/playlist.m3u8"),
  staticChannel("obs_radio", "OBS 라디오", "https://vod3.obs.co.kr:444/live/obsstream1/radio.stream/playlist.m3u8"),
  staticChannel("kookbang_fm", "국방FM", "https://mediaworks.dema.mil.kr/live_edge/audio.sdp/playlist.m3u8"),
  staticChannel("arirang_radio", "Arirang Radio", "https://amdlive-ch03-ctnd-com.akamaized.net/arirang_3ch/smil:arirang_3ch.smil/playlist.m3u8"),
  staticChannel("befm_busan", "부산영어방송(BEFM)", "https://live.cdn.smilecdn.com/befm905_live/live/playlist.m3u8"),
  staticChannel("ggn_gwangju", "글로벌광주방송(GGN)", "http://media.ggn.or.kr:8080/live", "icecast"),
];

// ---------- AFN (동적, XML 로드밸런서 응답 파싱) ----------
const AFN_CHANNELS: TerrestrialChannelMeta[] = [
  { channelId: "afn_osan", channelName: "AFN FM Humphreys", stationCode: "afn" },
  { channelId: "afn_daegu", channelName: "AFN FM Daegu", stationCode: "afn" },
  { channelId: "afn_kunsan", channelName: "AFN FM Kunsan", stationCode: "afn" },
];

// ---------- 지역 공동체 라디오 (전부 Icecast/MP3 직송) ----------
const COMMUNITY_CHANNELS: TerrestrialChannelMeta[] = [
  staticChannel("community_geumgang", "금강FM", "http://icecast.radios.kr:8000/keumkangfm", "icecast"),
  staticChannel("community_yeongju", "영주FM", "http://icecast.radios.kr:8000/yeongjufm", "icecast"),
  staticChannel("community_gwanak", "관악FM", "http://icecast.radios.kr:8000/gwanakfm", "icecast"),
  staticChannel("community_gwangju", "광주FM", "http://radiostream.communityradio.kr/live", "icecast"),
  staticChannel("community_mapo", "마포FM", "http://onair.mapofm.net/mapofm", "icecast"),
  staticChannel("community_seongnam", "성남FM", "http://onair.mapofm.net/seongnamfm", "icecast"),
  staticChannel("community_seongseo", "성서공동체FM", "http://onair.mapofm.net/scnfm", "icecast"),
  staticChannel("community_okcheon", "옥천FM", "http://icecast.radios.kr:8000/obn", "icecast"),
  staticChannel("community_sejong", "세종FM", "http://icecast.radios.kr:8000/sejongfm", "icecast"),
  staticChannel("community_gbs", "GBS고려방송", "http://icecast.radios.kr:8000/crfm", "icecast"),
  staticChannel("community_hanbat", "한밭FM", "http://115.68.194.186:8000/hanbatfm", "icecast"),
  staticChannel("community_seongju", "성주FM", "http://icecast.radios.kr:8000/sjfm", "icecast"),
  staticChannel("community_namhae", "남해FM", "http://icecast.radios.kr:8000/namhaefm", "icecast"),
  staticChannel("community_sangju", "상주FM", "http://icecast.radios.kr:8000/sangjufm", "icecast"),
  staticChannel("community_seodaemun", "서대문FM", "http://icecast.radios.kr:8000/sdmfm", "icecast"),
  staticChannel("community_suwon", "수원FM", "http://onair.mapofm.net/sonefm", "icecast"),
  // bsod.kr 원본 재생목록 제목 기준으로 이름을 "연제공동체라디오"로 바로잡음(예전엔 "우리FM"으로 오기재)
  staticChannel("community_uri", "연제공동체라디오", "http://icecast.radios.kr:8000/yeonjefm", "icecast"),
  staticChannel("community_suncheon", "순천미디어네트워크", "http://icecast.radios.kr:8000/suncheonfm", "icecast"),
  staticChannel("community_guri", "구리FM", "http://icecast.radios.kr:8000/gurifm", "icecast"),
  staticChannel("community_daegudong", "대구동구FM", "http://icecast.radios.kr:8000/daegufm", "icecast"),
  staticChannel("community_jeonju", "전주FM", "http://radiostream.communityradio.kr/jcfm1", "icecast"),
  staticChannel("community_danwon", "단원FM", "http://radiostream.communityradio.kr/dwfm1", "icecast"),
  staticChannel("community_taebaek", "태백FM", "http://icecast.radios.kr:8000/taebaekfm", "icecast"),
];

export const TERRESTRIAL_CATALOG: TerrestrialChannelMeta[] = withRegions([
  ...withGroup(KBS_CHANNELS, "KBS"),
  ...withGroup([...MBC_NATIONAL_DYNAMIC, ...MBC_BUSAN_DYNAMIC, ...MBC_REGIONAL_STATIC], "MBC"),
  ...withGroup([...SBS_NATIONAL_DYNAMIC, ...SBS_REGIONAL_STATIC], "SBS"),
  ...withGroup(CBS_CHANNELS, "CBS"),
  ...withGroup(CPBC_CHANNELS, "CPBC (가톨릭평화방송)"),
  ...withGroup(FEBC_CHANNELS, "FEBC (극동방송)"),
  ...withGroup(BBS_CHANNELS, "BBS (불교방송)"),
  ...withGroup(TBN_CHANNELS, "TBN (교통방송)"),
  ...withGroup(TBS_CHANNELS, "TBS"),
  ...withGroup(WBS_CHANNELS, "WBS (원음방송)"),
  ...withGroup(EBS_CHANNELS, "EBS"),
  ...withGroup(KUGAK_CHANNELS, "국악방송"),
  ...withGroup(MISC_CHANNELS, "기타"),
  ...withGroup(AFN_CHANNELS, "AFN"),
  ...withGroup(COMMUNITY_CHANNELS, "지역 공동체 라디오"),
]);
