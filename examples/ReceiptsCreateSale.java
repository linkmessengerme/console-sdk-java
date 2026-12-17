import me.linkmessenger.console.LinkClient;
import me.linkmessenger.console.receipts.CreateReceiptRequest;
import me.linkmessenger.console.receipts.Line;
import me.linkmessenger.console.receipts.PaymentInfo;
import me.linkmessenger.console.receipts.PaymentMethod;
import me.linkmessenger.console.receipts.Receipt;
import me.linkmessenger.console.receipts.ReceiptKind;
import me.linkmessenger.console.receipts.ReceiptRef;
import me.linkmessenger.console.receipts.RecipientLimitException;
import me.linkmessenger.console.receipts.RecipientNotFoundException;
import me.linkmessenger.console.receipts.SenderNotReadyException;

/**
 * Sends a sale receipt to a Link user and reads it back ({@code receipts-create-sale}). Set {@code LINK_KEY_FILE}
 * to the key file downloaded from Console; {@code LINK_API_BASE_URL} is optional.
 *
 * <p>Receipts are in beta: they work once Link enables them for your project. Use a Test key file while you
 * integrate.
 */
public final class ReceiptsCreateSale {
    private ReceiptsCreateSale() {
    }

    /**
     * Runs the example.
     *
     * @param args unused
     */
    public static void main(String[] args) {
        LinkClient client = Examples.client();

        // Amounts are integers in minor units (cents for USD). The idempotency key is derived from the external
        // id, so repeating this call after a timeout never issues a second receipt.
        CreateReceiptRequest request = CreateReceiptRequest.builder()
            .externalId("order-42")
            .kind(ReceiptKind.SALE)
            .phone("+15555550100") // or .miniappSubject(new MiniappSubject(appId, sub)) for a user of your mini app
            .currency("USD")
            .locale("en-US")
            .addLine(new Line("Green tea", "100 g", 2, 450, 900))
            .deliveryFee(300)
            .payment(new PaymentInfo(PaymentMethod.CARD_ONLINE, "Visa 4242"))
            .build();
        ReceiptRef ref;
        try {
            ref = client.receipts().create(request);
        } catch (RecipientNotFoundException e) {
            System.err.println("this phone number has no Link account");
            System.exit(1);
            return;
        } catch (RecipientLimitException | SenderNotReadyException e) {
            System.err.println("not sent; try again later with the same external id");
            System.exit(1);
            return;
        }
        System.out.println("receipt " + ref.id() + " number=" + ref.number() + " delivery=" + ref.deliveryStatus());

        // Delivery is asynchronous; read the receipt later (or subscribe to receipt webhooks).
        Receipt current = client.receipts().getByExternalId("order-42");
        System.out.println("total=" + current.total() + " " + current.currency()
            + " delivery=" + current.deliveryStatus());
    }
}
