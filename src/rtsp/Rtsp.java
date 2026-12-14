package rtsp;

import video.VideoMetadata;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.StringWriter;
import java.net.URI;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

public class Rtsp extends RtspDemo{
    public Rtsp(URI url, int rtpRcvPort) {
        super(url, rtpRcvPort);
    }

    public Rtsp(BufferedReader RTSPBufferedReader, BufferedWriter RTSPBufferedWriter) {
        super(RTSPBufferedReader, RTSPBufferedWriter);
    }

    @Override
    public boolean play() {
        // request is only valid if client is in correct state
        if (state != State.READY) {
            log.warning("RTSP state: " + state);
            return false;
        }
        RTSPSeqNb++;  // increase RTSP sequence number for every RTSP request sent
        send_RTSP_request("PLAY");
        // Wait for the response
        log.info("Wait for response...");
        int code = parse_server_response();
        if (code == 404) {
            log.warning("File not found");
            return false;
        } else {
            state = State.PLAYING;
            log.info("New RTSP state: PLAYING\n");
            return true;
        }
    }

    @Override
    public boolean pause() {
        // request is only valid if client is in correct state
        if (state != State.PLAYING) {
            log.warning("RTSP state: " + state);
            return false;
        }
        RTSPSeqNb++;  // increase RTSP sequence number for every RTSP request sent
        send_RTSP_request("PAUSE");
        // Wait for the response
        log.info("Wait for response...");
        int code = parse_server_response();
        if (code == 404) {
            log.warning("File not found");
            return false;
        } else {
            state = State.READY;
            log.info("New RTSP state: READY\n");
            return true;
        }
    }

    @Override
    public boolean teardown() {
        // request is only valid if client is in correct state
        if (state != State.READY) {
            log.warning("RTSP state: " + state);
            return false;
        }
        RTSPSeqNb++;  // increase RTSP sequence number for every RTSP request sent
        send_RTSP_request("TEARDOWN");
        // Wait for the response
        log.info("Wait for response...");
        int code = parse_server_response();
        if (code == 404) {
            log.warning("File not found");
            return false;
        } else {
            state = State.INIT;
            log.info("New RTSP state: INIT\n");
            return true;
        }
    }

    @Override
    public void options() {
        RTSPSeqNb++;  // increase RTSP sequence number for every RTSP request sent
        send_RTSP_request("OPTIONS");
        // Wait for the response
        log.info("Wait for response...");
        int code = parse_server_response();
        if (code == 200) {
            log.info("Framerate: " + getFramerate());
            log.info("Videolength: " + getDuration() + " seconds");
        } else {
            log.warning("OPTIONS error: " + code);
        }
    }

    @Override
    public void describe() {
        RTSPSeqNb++;  // increase RTSP sequence number for every RTSP request sent
        send_RTSP_request("DESCRIBE");
        // Wait for the response
        log.info("Wait for response...");
        int code = parse_server_response();
        if (code == 200) {
            log.info("Framerate: " + getFramerate());
            log.info("Videolength: " + getDuration() + " seconds");
        } else {
            log.warning("DESCRIBE error: " + code);
        }
    }

    @Override
    public String getDescribe(VideoMetadata meta, int RTP_dest_port) {
        StringWriter rtspHeader = new StringWriter();
        StringWriter rtspBody = new StringWriter();

        // Write the body first, so we can get the size later

        // Session description
        // v=  (protocol version)
        // o=  (owner/creator and session identifier).
        // s=  (session name)
        rtspBody.write("v=0" + CRLF);
        rtspBody.write("o=- 0 0 IN IP4 0.0.0.0" + CRLF);
        rtspBody.write("s=RTSP-Streaming" + CRLF);
        rtspBody.write("i=*" + CRLF); //Optional

        // Time description
        // t= (time the session is active)
        rtspBody.write("t=0 0" + CRLF);
        // Stream control
        //

        // Media description
        // m=  (media name and transport address)

        // MJPEG
        rtspBody.write("m=video " + RTP_dest_port + " RTP/AVP  " + MJPEG_TYPE + CRLF);
        rtspBody.write("a=control:trackID=0" + CRLF);
        rtspBody.write("a=rtpmap:" + MJPEG_TYPE + " JPEG/90000" + CRLF);

        // H.264
        rtspBody.write("m=video " + RTP_dest_port + " RTP/AVP 96" + CRLF);
        rtspBody.write("a=control:trackID=1" + CRLF);
        rtspBody.write("a=rtpmap:96 H264/90000" + CRLF);

        // G.711
        rtspBody.write("m=audio " + RTP_dest_port + " RTP/AVP 0" + CRLF);
        rtspBody.write("a=control:trackID=2" + CRLF);
        rtspBody.write("a=rtpmap:" + "0" + " PCMU/8000" + CRLF);

        rtspBody.write("a=framerate:" + meta.getFramerate() + CRLF);
        rtspBody.write("a=range:npt=0-");
        if (meta.getDuration() > 0.0) {
            rtspBody.write(Double.toString(meta.getDuration()));
        }
        rtspBody.write(CRLF);

        rtspHeader.write("CSeq: " + RTSPSeqNb + CRLF);
        rtspHeader.write("Content-Base: " + VideoFileName + CRLF);
        rtspHeader.write("Content-Type: " + "application/sdp" + CRLF);
        rtspHeader.write("Content-Length: " + rtspBody.toString().length() + CRLF);
        rtspHeader.write(CRLF);

        return rtspHeader + rtspBody.toString();
    }

    @Override
    public void send_RTSP_request(String request_type) {
        Map<String, String> commands = new HashMap<>();

        commands.put("SETUP","SETUP " + url + "/trackID=0 RTSP/1.0" + CRLF + "CSeq: " + RTSPSeqNb + CRLF + "Transport: RTP/AVP;unicast;client_port="+RTP_RCV_PORT+CRLF+CRLF);
        commands.put("PLAY","PLAY " + url + "RTSP/1.0" + CRLF + "CSeq: " + RTSPSeqNb + CRLF + "Session: 123456"+CRLF+CRLF);
        commands.put("PAUSE","PAUSE " + url + "RTSP/1.0" + CRLF + "CSeq: " + RTSPSeqNb + CRLF + "Session: 123456"+CRLF+CRLF);
        commands.put("TEARDOWN","TEARDOWN " + url + "RTSP/1.0" + CRLF + "CSeq: " + RTSPSeqNb + CRLF + "Session: 123456"+CRLF+CRLF);
        commands.put("DESCRIBE","DESCRIBE " + url + " RTSP/1.0" + CRLF + "CSeq: " + RTSPSeqNb + CRLF + "Accept: application/sdp" + CRLF + CRLF);
        commands.put("OPTIONS","OPTIONS " + url + " RTSP/1.0" + CRLF + "CSeq: " + RTSPSeqNb +  CRLF + CRLF);

        if (commands.containsKey(request_type)) {
            String command = commands.get(request_type);
            try {
                this.RTSPBufferedWriter.write(command);
                this.RTSPBufferedWriter.flush();
            } catch (IOException e) {
                throw new RuntimeException(e);
            }

            log.info(command);
        } else {
            log.warning("Unknown request type " + request_type);
        }
    }
}
