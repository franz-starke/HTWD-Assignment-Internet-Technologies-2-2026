package rtp;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

public class FecHandler extends FecHandlerDemo{
    public FecHandler(int size) {
        super(size);
    }

    public FecHandler(boolean useFec) {
        super(useFec);
    }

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
}
