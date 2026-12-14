# HTWD Assignment Internet Technologies 2 Franz Starke 2026

This document is a long markdown file containing a conclusion to all assignment tasks. The original task description can be found [here](./rtsp-streaming.md).

- [HTWD Assignment Internet Technologies 2 Franz Starke 2026](#htwd-assignment-internet-technologies-2-franz-starke-2026)
   * [1. RTSP Protocol: Client Methods](#1-rtsp-protocol-client-methods)
   * [2. SDP Protocol: DESCRIBE Method](#2-sdp-protocol-describe-method)
   * [3. RTP Protocol: Header Implementation](#3-rtp-protocol-header-implementation)
   * [4. Analysis of Error Statistics Without Error Correction](#4-analysis-of-error-statistics-without-error-correction)
      + [4.1 Observations](#41-observations)
      + [4.2 Theoretical Calculation of Frame Loss Probability](#42-theoretical-calculation-of-frame-loss-probability)
         - [Calculated results](#calculated-results)
         - [Example calculations](#example-calculations)
      + [4.3 Simulation Results](#43-simulation-results)
      + [4.4 Graphical Representation](#44-graphical-representation)
   * [5. Implementation of Forward Error Correction (FEC)](#5-implementation-of-forward-error-correction-fec)
   * [6. Analysis of the Performance of the Implemented FEC Method](#6-analysis-of-the-performance-of-the-implemented-fec-method)
      + [6.1. Parameter Selection](#61-parameter-selection)
      + [6.2. Determining Packet Loss Rates Through Simulation](#62-determining-packet-loss-rates-through-simulation)
      + [6.3. Theoretical Estimation of Packet Loss Rates](#63-theoretical-estimation-of-packet-loss-rates)
      + [6.4. Estimation of Image Defect Probability](#64-estimation-of-image-defect-probability)
         - [**Measured image defect probabilities**](#measured-image-defect-probabilities)
         - [**Theoretical image defect probabilities**](#theoretical-image-defect-probabilities)
   * [7. Generation of JPEG Restart Markers](#7-generation-of-jpeg-restart-markers)
   * [8. Error Concealment](#8-error-concealment)
   * [9. Reed–Solomon Coding](#9-reedsolomon-coding)
      + [9.1 Manual Calculation](#91-manual-calculation)
         - [**Information word**](#information-word)
         - [**Encoding**](#encoding)
         - [**Erasure simulation**](#erasure-simulation)
         - [**Erasure correction**](#erasure-correction)
      + [9.2 Programming Part](#92-programming-part)
   * [10. Improvements](#10-improvements)

## 1. RTSP Protocol: Client Methods

The RTSP client functionality was implemented in the `rtsp.Rtsp` class by completing the button handlers for all supported RTSP methods (`PLAY`, `PAUSE`, and `TEARDOWN`. `SETUP` already existed in `rtsp.RtspDemo`). Each handler validates the current client state, increments the RTSP sequence number, sends the corresponding request, parses the server response, and updates the client state accordingly.

```java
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
```

Additionally, the `send_RTSP_request()` method was implemented using a `HashMap` to map each request type to its corresponding RTSP message. The requests are transmitted to the server through the existing `RTSPBufferedWriter`, including the required headers and sequence numbers.

```java
@Override
public void send_RTSP_request(String request_type) {
    Map<String, String> commands = new HashMap<>();

    commands.put("SETUP","SETUP " + url + "/trackID=0 RTSP/1.0" + CRLF + "CSeq: " + RTSPSeqNb + CRLF + "Transport: RTP/AVP;unicast;client_port="+RTP_RCV_PORT+CRLF+CRLF);
    commands.put("PLAY","PLAY " + url + "RTSP/1.0" + CRLF + "CSeq: " + RTSPSeqNb + CRLF + "Session: 123456"+CRLF+CRLF);
    commands.put("PAUSE","PAUSE " + url + "RTSP/1.0" + CRLF + "CSeq: " + RTSPSeqNb + CRLF + "Session: 123456"+CRLF+CRLF);
    commands.put("TEARDOWN","TEARDOWN " + url + "RTSP/1.0" + CRLF + "CSeq: " + RTSPSeqNb + CRLF + "Session: 123456"+CRLF+CRLF);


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
```

## 2. SDP Protocol: DESCRIBE Method

Button listeners for the `OPTIONS` and `DESCRIBE` methods were implemented to enable the corresponding RTSP requests and parsing server responses. The `OPTIONS` handler retrieves and logs the video's framerate and duration based on the server response.

```java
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
``` 

Additionally, the `getDescribe()` method was implemented to generate an SDP response containing the session description and media information for MJPEG, H.264 (Video), and G.711 (Audio) streams. The response includes the relevant RTP port, stream identifiers (trackID), framerate, duration range, and SDP headers, with metadata provided through the VideoMetadata object.

```java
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
```

## 3. RTP Protocol: Header Implementation

The `setRtpHeader()` method in the `rtp.RtpPacket` class was implemented to construct the RTP header according to the protocol specification. The method encodes the header fields, including version, padding, extension, marker, payload type, sequence number, timestamp, and SSRC, into the corresponding byte positions. This ensures the correct RTP packet structure required for transmitting and playing the demo video.

```java
@Override
    void setRtpHeader() {
        header[0] = (byte) ((Version << 6) | (Padding << 5) | (Extension << 4) | CC);
        header[1] = (byte) ((Marker << 7) | (PayloadType));
        header[2] = (byte) (SequenceNumber >> 8);
        header[3] = (byte) (SequenceNumber & 0xFF);

        header[4] = (byte) (TimeStamp >> 24);
        header[5] = (byte) (TimeStamp >> 16);
        header[6] = (byte) (TimeStamp >> 8);
        header[7] = (byte) (TimeStamp & 0xFF);

        header[8]  = (byte) (Ssrc >> 24);
        header[9]  = (byte) (Ssrc >> 16);
        header[10] = (byte) (Ssrc >> 8);
        header[11] = (byte) (Ssrc & 0xFF);
    }
```

## 4. Analysis of Error Statistics Without Error Correction

### 4.1 Observations

The video playback was tested with different channel packet loss probabilities.
- At approximately **5% packet loss**, video playback becomes noticeably impaired.
- At approximately **9% packet loss**, a significant degradation in video quality can be observed.

### 4.2 Theoretical Calculation of Frame Loss Probability

The RTP streaming implementation divides each JPEG image into multiple RTP packets. An image is considered lost if at least one of its RTP packets is lost.
The following variables are used:

- p: Channel packet loss probability
- n: Number of RTP packets per image
- p<sub>image</sub>: Probability of losing an entire image

The probability of successfully receiving a single packet is:

p<sub>success</sub> = 1-p

Assuming independent packet losses, the probability of receiving all packets belonging to an image is:

p<sub>no loss</sub> = (1-p)<sup>n</sup>

The probability of losing an entire image is:

p<sub>image</sub>=1-(1-p)<sup>n</sup>

#### Calculated results

The following table shows the theoretical image loss probability for channel packet loss rates of 2% and 10%.

| RTP packets per image | 2% channel loss | 10% channel loss |
|:---:|:---:|:---:|
| 1 | 2.00% | 10.00% |
| 2 | 3.96% | 19.00% |
| 5 | 9.61% | 40.95% |
| 10 | 18.29% | 65.13% |
| 20 | 33.24% | 87.84% |

#### Example calculations

For two RTP packets per image and a channel loss probability of 2%:

p<sub>image</sub>=1-(1-0.02)<sup>2</sup>

p<sub>image</sub>=0.0396=3.96%

For ten RTP packets per image and a channel loss probability of 10%:

p<sub>image</sub>=1-(1-0.1)<sup>10</sup>

p<sub>image</sub>=0.6513=65.13%

The results show that the probability of losing an entire image increases with the number of RTP packets required to transmit it.

### 4.3 Simulation Results

The theoretical calculations were compared against the simulation using channel packet loss probabilities of 2% and 10%.

The measured packet loss rates were:

| Configured channel loss | Measured RTP loss |
|:---:|:---:|
| 2% | 2.38% |
| 10% | 10.29% |

The measured values are relatively close to the configured probabilities.

However, theoretical and simulated results may differ due to random packet loss, the finite number of transmitted packets and statistical variations during the simulation.

The image loss probability also depends on the number of RTP packets required for each image.

### 4.4 Graphical Representation

The theoretical image loss probabilities where visualized using the following Python script instead of GNUPLOT.

```python
import numpy as np
import matplotlib.pyplot as plt

p = np.linspace(0, 1, 1000)

for n in [1, 2, 5, 10, 20]:
    plt.plot(p * 100, (1 - (1 - p)**n) * 100, label=f"{n} RTP packets/image")

plt.xlabel("Channel packet loss (%)")
plt.ylabel("Image loss probability (%)")
plt.title("Image Loss Probability vs. Channel Packet Loss")
plt.grid()
plt.legend()
plt.show()
```

The resulting graph illustrates how increasing the number of RTP packets per image amplifies the impact of channel packet loss.

![Task 4 Graph image loss](images/task_4_graph.png)

## 5. Implementation of Forward Error Correction (FEC)

The FEC error correction functionality was implemented in the `FecHandler` class using the provided `FecPacket` implementation, following the architecture specified in RFC 5109. The `checkCorrection()` method determines whether a missing RTP packet can be reconstructed by checking the availability of its corresponding FEC packet and identifying whether exactly one media packet is missing from the associated FEC group.

```java
@Override
boolean checkCorrection(int nr, HashMap<Integer, RtpPacket> mediaPackets) {
    if (fecNr.containsKey(nr)) {
        int fecPacketNr = fecNr.get(nr);
        if (fecStack.get(fecPacketNr) != null) {
            List<Integer> missingList = new ArrayList<>();

            for (int packet : fecList.get(nr) ) {
                if (mediaPackets.get(packet) == null) {
                    missingList.add(packet);
                    if (missingList.size() >= 2) {
                        break;
                    }
                }
            }
            return missingList.size() == 1;
        }
    }
    return false;
}
```

The `correctRtp()` method reconstructs missing RTP packets by combining the available media packets with the corresponding FEC packet. The recovered packet is then returned for further processing by the RTP handler.

```java
@Override
RtpPacket correctRtp(int nr, HashMap<Integer, RtpPacket> mediaPackets) {
    if (mediaPackets.containsKey(nr)) { return mediaPackets.get(nr); }
    int fecPacketNr = fecNr.get(nr);
    FecPacket fecPacket = fecStack.get(fecPacketNr);
    for (int packet : fecList.get(nr)) {
        if (mediaPackets.containsKey(packet)) {
            fecPacket.addRtp(mediaPackets.get(packet));
        }
    }
    return fecPacket.getLostRtp(nr);
}
```

## 6. Analysis of the Performance of the Implemented FEC Method

### 6.1. Parameter Selection

The first experiment examined the performance of FEC with a group size of k=2 at a channel packet loss rate of 10%. According to the receiver statistics, the residual packet loss rate after FEC decoding was approximately **2.1%**.

![Task 6 1 statistic](images/task_6_1_statistic.png)

This demonstrates that FEC can recover a significant proportion of lost RTP packets. However, some packets cannot be reconstructed if more errors occur in a group than the FEC method can correct.

### 6.2. Determining Packet Loss Rates Through Simulation

The simulation was performed with four different FEC group sizes: k=2, k=6, k=12, and k=48. For each group size, the channel packet loss probability P<sub>e</sub> was varied between 0 and 1. The residual packet loss probability was read from the receiver statistics as the ratio after FEC decoding.

The measured results are shown in the following table:

| Channel loss P<sub>e</sub> | k=2 | k=6 | k=12 | k=48 |
|:---:|:---:|:---:|:---:|:---:|
| 0.1 | 0.021 | 0.051 | 0.090 | 0.105 |
| 0.2 | 0.074 | 0.150 | 0.197 | 0.204 |
| 0.3 | 0.160 | 0.270 | 0.304 | 0.306 |
| 0.4 | 0.261 | 0.385 | 0.409 | 0.407 |
| 0.5 | 0.380 | 0.500 | 0.508 | 0.506 |
| 0.6 | 0.510 | 0.610 | 0.610 | 0.607 |
| 0.7 | 0.648 | 0.710 | 0.708 | 0.711 |
| 0.8 | 0.777 | 0.810 | 0.810 | 0.812 |
| 0.9 | 0.900 | 0.913 | 0.901 | 0.904 |
| 1.0 | 1.000 | 1.000 | 1.000 | 1.000 |

The results show that the packet loss increases as the channel packet loss rate increases. At low channel loss rates, smaller FEC groups perform better in these measurements. For example, at a channel loss rate of 10%, the measured residual loss is 2.1% for k=2, compared with 10.5% for k=48.

### 6.3. Theoretical Estimation of Packet Loss Rates

For the theoretical calculation, an FEC group consists of k media packets and one additional FEC packet. The group fails if at least two packets are lost, since the implemented method can reconstruct only one missing media packet per group.

The group failure probability is therefore:

P<sub>G</sub> = 1 - (1-P<sub>e</sub>)<sup>k+1</sup> - (k+1)P<sub>e</sub>(1-P<sub>e</sub>)<sup>k</sup>

The approximate residual packet loss probability is calculated using:

P<sub>packet</sub> = min(1,2/k)P<sub>G</sub>

This approximation is particularly useful for low channel packet loss rates. The theoretical results are:

| Channel loss P<sub>e</sub> | k=2 | k=6 | k=12 | k=48 |
|:---:|:---:|:---:|:---:|:---:|
| 0.1 | 0.028 | 0.050 | 0.063 | 0.040 |
| 0.2 | 0.104 | 0.141 | 0.127 | 0.042 |
| 0.3 | 0.216 | 0.228 | 0.137 | 0.028 |
| 0.4 | 0.352 | 0.271 | 0.114 | 0.014 |
| 0.5 | 0.500 | 0.281 | 0.082 | 0.005 |
| 0.6 | 0.648 | 0.265 | 0.053 | 0.001 |
| 0.7 | 0.784 | 0.228 | 0.031 | 0.001 |
| 0.8 | 0.896 | 0.174 | 0.015 | 0.001 |
| 0.9 | 0.972 | 0.105 | 0.005 | 0.001 |

![task 6 3 statistic](images/task_6_3_statistic.png)

The theoretical and measured results differ, particularly for larger group sizes. For example, at a channel loss rate of 10%, the theoretical residual loss for k=48 is approximately 4.0%, whereas the simulation gives 10.5%. These differences can result from the assumptions made in the approximation, the actual packet grouping and the finite number of packets processed during the simulation.

The theoretical approximation should primarily be interpreted in the low-loss region. At very high channel loss rates, its assumptions no longer provide a reliable description of the actual FEC behavior.

A small python script was used to generate the graphs.

```py
import numpy as np
import matplotlib.pyplot as plt

p = np.linspace(0, 1, 1000)
group_sizes = [2, 6, 12, 48]
p_measured = np.arange(0.1, 1.1, 0.1)

measured = {
    2:  [0.021, 0.074, 0.160, 0.261, 0.380,
         0.510, 0.648, 0.777, 0.900, 1.000],
    6:  [0.051, 0.150, 0.270, 0.385, 0.500,
         0.610, 0.710, 0.810, 0.913, 1.000],
    12: [0.090, 0.197, 0.304, 0.409, 0.508,
         0.610, 0.708, 0.810, 0.901, 1.000],
    48: [0.105, 0.204, 0.306, 0.407, 0.506,
         0.607, 0.711, 0.812, 0.904, 1.000]
}

for k in group_sizes:
    group_failure = (1 - (1 - p)**(k + 1) - (k + 1) * p * (1 - p)**k)
    packet_loss = min(1, 2 / k) * group_failure

    line, = plt.plot(p * 100, packet_loss * 100, label=f"Theoretical k={k}")
    plt.plot(p_measured * 100, np.array(measured[k]) * 100, linestyle=":", marker="o", color=line.get_color(), label=f"Measured k={k}")

plt.xlabel("Channel packet loss (%)")
plt.ylabel("Residual packet loss after FEC (%)")
plt.title("Theoretical vs. Measured Residual Packet Loss")
plt.grid()
plt.legend(title="FEC group size")
plt.xlim(0, 100)
plt.ylim(0, 100)
plt.tight_layout()
plt.show()
```

### 6.4. Estimation of Image Defect Probability

An image is considered defective if at least one of its RTP packets cannot be recovered. Assuming independent packet losses, the probability of an image defect is:

P<sub>image</sub> = 1 - (1-P<sub>packet</sub>)<sup>n</sup>

Here, n represents the number of RTP packets required to transmit one image. The calculation was performed for 1, 5, and 20 RTP packets per image, using the theoretical residual packet loss probabilities for all four FEC group sizes.

#### **Measured image defect probabilities**

**1 RTP packet per image**

| P<sub>e</sub> | k=2 | k=6 | k=12 | k=48 |
|:---:|:---:|:---:|:---:|:---:|
| 0.0  | 0.000 | 0.000 | 0.000 | 0.000 |
| 0.1  | 0.021 | 0.051 | 0.090 | 0.105 |
| 0.2  | 0.074 | 0.150 | 0.197 | 0.204 |
| 0.3  | 0.160 | 0.270 | 0.304 | 0.306 |
| 0.4  | 0.261 | 0.385 | 0.409 | 0.407 |
| 0.5  | 0.380 | 0.500 | 0.508 | 0.506 |
| 0.6  | 0.510 | 0.610 | 0.610 | 0.607 |
| 0.7  | 0.648 | 0.710 | 0.708 | 0.711 |
| 0.8  | 0.777 | 0.810 | 0.810 | 0.812 |
| 0.9  | 0.900 | 0.913 | 0.901 | 0.904 |
| 1.0  | 1.000 | 1.000 | 1.000 | 1.000 |

**5 RTP packets per image**

| P<sub>e</sub> | k=2 | k=6 | k=12 | k=48 |
|:---:|:---:|:---:|:---:|:---:|
| 0.0  | 0.000000 | 0.000000 | 0.000000 | 0.000000 |
| 0.1  | 0.100682 | 0.230283 | 0.375968 | 0.425731 |
| 0.2  | 0.319145 | 0.556295 | 0.666130 | 0.680430 |
| 0.3  | 0.581788 | 0.792693 | 0.836677 | 0.839011 |
| 0.4  | 0.779595 | 0.912022 | 0.927900 | 0.926671 |
| 0.5  | 0.908387 | 0.968750 | 0.971171 | 0.970581 |
| 0.6  | 0.971752 | 0.990978 | 0.990978 | 0.990625 |
| 0.7  | 0.994596 | 0.997949 | 0.997877 | 0.997984 |
| 0.8  | 0.999449 | 0.999752 | 0.999752 | 0.999765 |
| 0.9  | 0.999990 | 0.999995 | 0.999990 | 0.999992 |
| 1.0  | 1.000000 | 1.000000 | 1.000000 | 1.000000 |

**20 RTP packets per image**

| P<sub>e</sub> | k=2 | k=6 | k=12 | k=48 |
|:---:|:---:|:---:|:---:|:---:|
| 0.0  | 0.000000 | 0.000000 | 0.000000 | 0.000000 |
| 0.1  | 0.345885 | 0.648986 | 0.848355 | 0.891242 |
| 0.2  | 0.785108 | 0.961240 | 0.987575 | 0.989571 |
| 0.3  | 0.969410 | 0.998153 | 0.999288 | 0.999328 |
| 0.4  | 0.997640 | 0.999940 | 0.999973 | 0.999971 |
| 0.5  | 0.999930 | 0.999999 | 0.999999 | 0.999999 |
| 0.6  | 0.999999 | 1.000000 | 1.000000 | 1.000000 |
| 0.7  | 1.000000 | 1.000000 | 1.000000 | 1.000000 |
| 0.8  | 1.000000 | 1.000000 | 1.000000 | 1.000000 |
| 0.9  | 1.000000 | 1.000000 | 1.000000 | 1.000000 |
| 1.0  | 1.000000 | 1.000000 | 1.000000 | 1.000000 |

#### **Theoretical image defect probabilities**

**1 RTP packet per image**

| P<sub>e</sub> | k=2 | k=6 | k=12 | k=48 |
|:---:|:---:|:---:|:---:|:---:|
| 0.00 | 0.000000 | 0.000000 | 0.000000 | 0.000000 |
| 0.02 | 0.001184 | 0.002619 | 0.004492 | 0.010700 |
| 0.04 | 0.004672 | 0.009793 | 0.015532 | 0.024520 |
| 0.06 | 0.010368 | 0.020592 | 0.030236 | 0.033373 |
| 0.08 | 0.018176 | 0.034198 | 0.046562 | 0.037982 |
| 0.10 | 0.028000 | 0.049898 | 0.063109 | 0.040129 |
| 0.12 | 0.039744 | 0.067075 | 0.078960 | 0.041057 |
| 0.14 | 0.053312 | 0.085199 | 0.093559 | 0.041436 |
| 0.16 | 0.068608 | 0.103819 | 0.106607 | 0.041583 |
| 0.18 | 0.085536 | 0.122555 | 0.117992 | 0.041637 |
| 0.20 | 0.104000 | 0.141094 | 0.127726 | 0.041657 |

**5 RTP packets per image**

| P<sub>e</sub> | k=2 | k=6 | k=12 | k=48 |
|:---:|:---:|:---:|:---:|:---:|
| 0.00 | 0.000000 | 0.000000 | 0.000000 | 0.000000 |
| 0.02 | 0.005906 | 0.013026 | 0.022259 | 0.052367 |
| 0.04 | 0.023143 | 0.048017 | 0.075283 | 0.116731 |
| 0.06 | 0.050776 | 0.098808 | 0.142311 | 0.156092 |
| 0.08 | 0.087636 | 0.159689 | 0.212117 | 0.176019 |
| 0.10 | 0.132376 | 0.225804 | 0.278153 | 0.185175 |
| 0.12 | 0.183540 | 0.293302 | 0.337186 | 0.189107 |
| 0.14 | 0.239614 | 0.359331 | 0.388075 | 0.190707 |
| 0.16 | 0.299090 | 0.421931 | 0.430868 | 0.191327 |
| 0.18 | 0.360511 | 0.479886 | 0.466220 | 0.191557 |
| 0.20 | 0.422516 | 0.532559 | 0.495030 | 0.191639 |

**20 RTP packets per image**

| P<sub>e</sub> | k=2 | k=6 | k=12 | k=48 |
|:---:|:---:|:---:|:---:|:---:|
| 0.00 | 0.000000 | 0.000000 | 0.000000 | 0.000000 |
| 0.02 | 0.023416 | 0.051094 | 0.086105 | 0.193580 |
| 0.04 | 0.089407 | 0.178673 | 0.268801 | 0.391345 |
| 0.06 | 0.188152 | 0.340417 | 0.458848 | 0.492799 |
| 0.08 | 0.307096 | 0.501391 | 0.614658 | 0.539035 |
| 0.10 | 0.433336 | 0.640744 | 0.728494 | 0.559184 |
| 0.12 | 0.555634 | 0.750578 | 0.806996 | 0.567632 |
| 0.14 | 0.665699 | 0.831525 | 0.859785 | 0.571033 |
| 0.16 | 0.758648 | 0.888335 | 0.895082 | 0.572346 |
| 0.18 | 0.832763 | 0.926820 | 0.918820 | 0.572833 |
| 0.20 | 0.888786 | 0.952257 | 0.934978 | 0.573007 |

![task 6 4 rtp 1](images/task_6_4_rtp_1.png)

![task 6 4 rtp 5](images/task_6_4_rtp_5.png)

![task 6 4 rtp 20](images/task_6_4_rtp_20.png)

The results show that the probability of an image defect increases with the number of RTP packets per image. Even a relatively low residual packet loss rate can therefore cause a high probability of image defects when many packets are required to transmit each image.

For example, at a channel loss rate of 10% and with k=2, the theoretical residual packet loss rate is 2.8%. This results in an image defect probability of approximately 2.8% for one RTP packet per image, 13.2% for five packets, and 43.3% for twenty packets.

Overall, the results demonstrate that FEC significantly reduces packet loss, but its effectiveness depends on the group size and the channel conditions. Smaller groups perform better in the measured low-loss scenarios, while the theoretical approximation predicts advantages for larger groups in some regions. The number of RTP packets required per image also has a substantial influence on the resulting image quality.

A small python script was used to generate the graphs.

```py
import numpy as np
import matplotlib.pyplot as plt

group_sizes = [2, 6, 12, 48]
image_sizes = [1, 5, 20]
p_measured = np.arange(0.0, 1.1, 0.1)

measured_packet_loss = {
    2:  [0.000, 0.021, 0.074, 0.160, 0.261, 0.380, 0.510, 0.648, 0.777, 0.900, 1.000],
    6:  [0.000, 0.051, 0.150, 0.270, 0.385, 0.500, 0.610, 0.710, 0.810, 0.913, 1.000],
    12: [0.000, 0.090, 0.197, 0.304, 0.409, 0.508, 0.610, 0.708, 0.810, 0.901, 1.000],
    48: [0.000, 0.105, 0.204, 0.306, 0.407, 0.506, 0.607, 0.711, 0.812, 0.904, 1.000]
}

p_theory = np.linspace(0, 1.0, 1000)

for n in image_sizes:
    plt.figure(figsize=(9, 6))
    for k in group_sizes:
        group_failure = (1 - (1 - p_theory)**(k + 1) - (k + 1) * p_theory * (1 - p_theory)**k)
        packet_loss_theory = min(1, 2 / k) * group_failure
        image_loss_theory = (1 - (1 - packet_loss_theory)**n)
        packet_loss_measured = np.array(measured_packet_loss[k])
        image_loss_measured = (1 - (1 - packet_loss_measured)**n)

        line, = plt.plot(p_theory * 100, image_loss_theory * 100, label=f"Theoretical k={k}")
        plt.plot(p_measured * 100, image_loss_measured * 100, linestyle=":", marker="o", color=line.get_color(), label=f"Measured k={k}")

    plt.xlabel("Channel packet loss (%)")
    plt.ylabel("Image defect probability (%)")
    plt.title(f"Image Defect Probability ({n} RTP packet(s) per image)")
    plt.xlim(0, 100)
    plt.ylim(0, 100)
    plt.grid()
    plt.legend()
    plt.tight_layout()
    plt.show()
```

## 7. Generation of JPEG Restart Markers

Restart markers were generated for each MCU row of the provided JPEG image using `jpegtran`, which was available in the `extra/libjpeg-turbo` package for arch. 

To set restart marker the following command was used:

```bash
jpegtran -copy all -restart 1b original.jpeg > task_7_restart_marker.jpeg
```

which resulted in restart markers for every MCU row.

**Original image:**

![Original JPEG image](images/task_7_original.jpeg)

**JPEG image with restart markers:**

![JPEG image with restart markers](images/task_7_restart_marker.jpeg)

The resulting images were then modified with a hex editor to simulate data corruption. The hexadecimal representations below show the modified data in both files.

**Corrupted image with restart markers:**

![Corrupted JPEG image with restart markers](images/task_7_restart_marker_corrupt.jpeg)

![Hexadecimal view of the corrupted image with restart markers](images/task_7_restart_marker_corrupt_hex.png)

**Corrupted image without restart markers:**

![Corrupted JPEG image without restart markers](images/task_7_no_restart_marker_corrupt.jpeg)

![Hexadecimal view of the corrupted image without restart markers](images/task_7_no_restart_marker_corrupt_hex.png)

The comparison shows that restart markers allow the JPEG decoder to regain synchronization at the next MCU row after corrupted data. Consequently, the corruption is mostly limited to the affected row. Without restart markers, the decoder can lose synchronization, causing errors to spread across the image. This can be seen in the corrupted image without restart markers, where a line is shifted on the right side and artifacts appear in the upper-left corner.

The demo video was also tested at a packet loss rate of 10%, both with and without restart markers (`htw-r1.mjpeg`, `htw-k.mjpeg`). With restart markers, the video occasionally displays gray horizontal lines where image data is missing or corrupted, but the remaining image can still be decoded. Without restart markers, the video exhibits more severe color glitches and image tearing because the decoder may lose synchronization beyond the affected data. Overall, restart markers help contain the visual impact of packet loss and make the video more resilient to transmission errors.

## 8. Error Concealment

The `setTransparency()` method in the JpegDisplay class was implemented to reduce visible artifacts caused by missing image data. The method combines the previous and current video frames by copying the previous frame as a background and overlaying the available portions of the current frame. Missing image sections are identified using the provided list, with each section corresponding to a 16-pixel-high MCU row. This allows corrupted or missing sections to be concealed using image data from the preceding frame, improving playback quality when combined with FEC (k=2).

```java
public class JpegDisplay extends JpegDisplayDemo {
    @Override
    BufferedImage setTransparency(BufferedImage back, BufferedImage foreground, List<Integer> list) {
        if (back == null) { return foreground; }
        if (foreground == null) { return back; }

        int width = foreground.getWidth();
        int height = foreground.getHeight();

        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);

        Graphics2D g = result.createGraphics();
        g.drawImage(back, 0, 0, width, height, null);
        g.dispose();

        for (int y = 0; y < height; y++) {
            int slice = y / 16;
            boolean lost = list != null && list.contains(slice);

            if (!lost) {
                for (int x = 0; x < width; x++) {
                    result.setRGB(x, y, foreground.getRGB(x, y));
                }
            }
        }
        return result;
    }
}
```

This implementation hides some video artifacts. It is almost not noticeable until around 10% package loss. From 10& to 20% it is very noticeable, and from 20% upwards the image quality is strongly degraded.

## 9. Reed–Solomon Coding

### 9.1 Manual Calculation

For this task, an RS(7,5,3)<sub>8</sub> code over GF(8) is used. The finite field is defined by the primitive polynomial:

p(x)=x<sup>3</sup>+x+1

#### **Information word**

(8,6,3,2,0) mod 8 = (0,6,3,2,0)

#### **Encoding**

The code uses two parity symbols. The generator polynomial is constructed using the roots α and α<sup>2</sup>:

g(x)=(x+α)(x+α<sup>2</sup>)

Since α=2 and α<sup>2</sup>=4, this results in:

g(x)=x<sup>2</sup>+6x+3

The information polynomial is multiplied by x<sup>2</sup>, which appends two zero symbols:

[0,6,3,2,0,0,0]

Polynomial division by the generator polynomial is then performed over GF(8). The intermediate results are:

| Step | Leading coefficient | Values XORed into the dividend | Result |
|:---:|:---:|:---:|:---|
| Initial | – | – | [0, 6, 3, 2, 0, 0, 0] |
| 1 | 6 | [6, 2, 1] | [0, 0, 1, 3, 0, 0, 0] |
| 2 | 1 | [1, 6, 3] | [0, 0, 0, 5, 3, 0, 0] |
| 3 | 5 | [5, 3, 4] | [0, 0, 0, 0, 0, 4, 0] |

The final remainder consists of the two parity symbols:

[4,0]

Therefore, the complete encoded codeword is:

[0,6,3,2,0,4,0]

#### **Erasure simulation**

The two erasure positions are determined by the last two digits of the S-number modulo 7:

2 mod 7 = 2

0 mod 7 = 0

Thus, positions 2 and 0 are erased. Since the positions are different, no additional position needs to be selected.

The original codeword is:

[0,6,3,2,0,4,0]

After erasing the symbols at positions 0 and 2, the received codeword becomes:

[0,6,0,2,0,4,0]

The erased symbol at position 0 was originally zero, so its numerical value does not visibly change. Nevertheless, its position is treated as an erasure and is supplied to the decoder.

#### **Erasure correction**

The missing symbols can be reconstructed using the two syndromes. Let u denote the missing symbol at position 0 and v the missing symbol at position 2.

The received codeword has the syndromes:

S<sub>1</sub>=R(α)=1

S<sub>2</sub>=R(α<sup>2</sup>)=6


The two missing symbols correspond to polynomial positions with exponents 6 and 4, respectively. Therefore, the syndrome equations are:

u*α<sup>6</sup>+v\*α<sup>4</sup>=1

u*α<sup>12</sup>+v\*α<sup>8</sup>=6

the equations become:

5u+6v=1

7u+2v=6

All additions and multiplications are performed in GF(8). Solving these equations gives:

u=0, v=3

Thus, both erased symbols are successfully reconstructed.

The corrected codeword is:

[0,6,3,2,0,4,0]

This matches the original encoded codeword, confirming that the two erasures have been successfully corrected.

### 9.2 Programming Part

A Reed–Solomon RS(7,5,3)<sub>8</sub> code was implemented using the ZXing Reed–Solomon library. The finite field GF(8) was configured using the primitive polynomial x<sup>3</sup>+x+1, represented by `0xB`.

For the example information word `[8, 6, 3, 2, 0]`, the generator polynomial is g(x)=x<sup>2</sup>+6x+3. Polynomial division produces the parity symbols `[4, 0]`, resulting in the encoded codeword `[0, 6, 3, 2, 0, 4, 0]`.

To test erasure correction, the symbols at positions 0 and 2 were erased. The received codeword was therefore `[0, 6, 0, 2, 0, 4, 0]`. The two erasure positions were supplied to the decoder, which reconstructed the original codeword.

The correction was verified by comparing the reconstructed codeword with the original encoded codeword. The comparison confirmed that both erased symbols were successfully recovered.

```java
public class ReedSolomonTest {

    public static void main(String[] args) throws ReedSolomonException {

        int[] codeword = {0, 6, 3, 2, 0, 0, 0}; // 86320

        GenericGF field = new GenericGF(0xB, 8, 1);
        ReedSolomonEncoder encoder = new ReedSolomonEncoder(field);
        encoder.encode(codeword, 2);

        int[] originalCodeword = codeword.clone();
        int[] erasedCodeword = codeword.clone();

        erasedCodeword[0] = 0;
        erasedCodeword[2] = 0;

        int[] erasures = {
                codeword.length - 1 - 0,
                codeword.length - 1 - 2
        };

        int[] receivedCodeword = erasedCodeword.clone();

        ReedSolomonDecoder decoder = new ReedSolomonDecoder(field, 1);
        decoder.decode(erasedCodeword, 2, erasures);

        System.out.println("Infowort: " + Arrays.toString(Arrays.copyOf(codeword, 5)));
        System.out.println("Codewort: " + Arrays.toString(originalCodeword));
        System.out.println("Codewort mit Auslöschungen: " + Arrays.toString(erasedCodeword));
        System.out.println("Empfangenes Codewort: " + Arrays.toString(receivedCodeword));
        System.out.println("Korrigiertes Codewort: " + Arrays.toString(erasedCodeword));
        System.out.println("Korrektur erfolgreich: " + Arrays.equals(originalCodeword, erasedCodeword));
    }
}
```

## 10. Improvements

To make the assignment more interesting for next time, I think the Reed Solomon tasks should be simplified. I would recommend showing how to modify the original ReedSolomonDecoder file into the one provided for the task. Then lib could be compiled with maven into a jar file that could be used for implementing the normal Reed Solomon Tasks.

> [!NOTE]  
> AI was used to help with grammar, spell checking and correcting as well as formatting.