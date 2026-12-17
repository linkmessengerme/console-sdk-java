import me.linkmessenger.console.LinkClient;
import me.linkmessenger.console.receipts.CreateReceiptRequest;
import me.linkmessenger.console.receipts.Line;
import me.linkmessenger.console.receipts.ReceiptKind;
import me.linkmessenger.console.receipts.ReceiptRef;
import me.linkmessenger.console.receipts.RefNotFoundException;
import me.linkmessenger.console.receipts.RefundExceedsTotalException;

/**
 * Refunds part of an issued receipt ({@code receipts-refund}). Set {@code LINK_KEY_FILE} to the key file and
 * {@code LINK_RECEIPT_ID} to the receipt to refund; {@code LINK_API_BASE_URL} is optional.
 *
 * <p>The refund goes to the recipient of the original receipt.
 */
public final class ReceiptsRefund {
    private ReceiptsRefund() {
    }

    /**
     * Runs the example.
     *
     * @param args unused
     */
    public static void main(String[] args) {
        String saleId = Examples.required("LINK_RECEIPT_ID");
        LinkClient client = Examples.client();

        // No phone or mini app user here: a refund always goes to the original recipient.
        CreateReceiptRequest request = CreateReceiptRequest.builder()
            .externalId("order-42-refund-1")
            .kind(ReceiptKind.REFUND)
            .refReceiptId(saleId)
            .currency("USD")
            .locale("en-US")
            .addLine(new Line("Green tea", "100 g", 1, 450, 450))
            .purpose("Item out of stock")
            .build();
        ReceiptRef ref;
        try {
            ref = client.receipts().create(request);
        } catch (RefundExceedsTotalException e) {
            System.err.println("the refunds would exceed the original total");
            System.exit(1);
            return;
        } catch (RefNotFoundException e) {
            System.err.println("no such receipt to refund");
            System.exit(1);
            return;
        }
        // An ApiException with HTTP 409 and no result code means the receipt has reached its refund limit and
        // cannot be changed any more.
        System.out.println("refund " + ref.id() + " number=" + ref.number());
    }
}
