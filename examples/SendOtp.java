import java.nio.file.Path;
import me.linkmessenger.console.ApiException;
import me.linkmessenger.console.LinkClient;
import me.linkmessenger.console.otp.SendOtpRequest;
import me.linkmessenger.console.otp.SendOtpResponse;

/**
 * Sends one OTP code. Set {@code LINK_KEY_FILE} to the key file downloaded from Console and {@code LINK_PHONE} to
 * the recipient in E.164.
 */
public final class SendOtp {
    private SendOtp() {
    }

    /**
     * Runs the example.
     *
     * @param args unused
     */
    public static void main(String[] args) {
        LinkClient client = LinkClient.fromFile(Path.of(Examples.required("LINK_KEY_FILE")));
        // Persist the key with the attempt and reuse it when retrying after a timeout.
        String key = LinkClient.newIdempotencyKey();
        try {
            SendOtpResponse resp = client.otp().send(SendOtpRequest.builder()
                .phone(Examples.required("LINK_PHONE"))
                .code("123456")
                .build(), key);
            System.out.println("request_id=" + resp.requestId() + " status=" + resp.status());
        } catch (ApiException e) {
            System.err.println("rejected: " + e.getCode() + " request_id=" + e.getRequestId());
            System.exit(1);
        }
    }
}
