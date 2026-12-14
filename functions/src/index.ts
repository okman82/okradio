import { initializeApp } from "firebase-admin/app";

initializeApp();

export { getStreamUrl } from "./gateway/getStreamUrl";
export { getChannelList } from "./gateway/getChannelList";
