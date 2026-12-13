package io.github.wxxsfxyzm.tetherncm;

public final class UsbRequestTest {
    public static void main(String[] args) {
        UsbRequest request = new UsbRequest();
        int first = request.begin();
        assert first != 0 && request.begin() == 0;
        assert request.finish() && !request.pending();
        int next = request.begin();
        assert !request.expire(first) && request.pending();
        assert request.expire(next) && !request.pending();
        assert request.begin() != 0;
        String[] rules = {"usb\\d", "rndis\\d"};
        String[] extended = UsbRequest.includeNcm(rules);
        assert extended.length == 3 && rules.length == 2;
        assert extended[0].equals(rules[0]) && extended[1].equals(rules[1]);
        assert UsbRequest.includeNcm(extended) == extended;
        assert "ncm0".matches(extended[2]);
        assert UsbRequest.hasNcm(new String[]{"wlan0", "ncm0"});
        assert !UsbRequest.hasNcm(new String[]{"usb0","rndis0","ncm10"});
        assert !UsbRequest.hasNcm(null);
    }
}
