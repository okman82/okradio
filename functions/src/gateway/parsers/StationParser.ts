export type StreamType = "hls" | "icecast" | "pls" | "aac";

export interface ResolvedStream {
  streamUrl: string;
  streamType: StreamType;
  channelName: string;
}

export interface StationParser {
  readonly stationCode: string;
  resolve(channelId: string): Promise<ResolvedStream>;
}

class ParserRegistry {
  private readonly parsers = new Map<string, StationParser>();

  register(parser: StationParser): void {
    this.parsers.set(parser.stationCode, parser);
  }

  get(stationCode: string): StationParser | undefined {
    return this.parsers.get(stationCode);
  }
}

export const parserRegistry = new ParserRegistry();
