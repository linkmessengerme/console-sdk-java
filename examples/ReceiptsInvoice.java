import java.time.Duration;
import java.time.Instant;
import me.linkmessenger.console.LinkClient;
import me.linkmessenger.console.receipts.CreateReceiptRequest;
import me.linkmessenger.console.receipts.InvoiceClosedException;
import me.linkmessenger.console.receipts.Line;
import me.linkmessenger.console.receipts.MarkInvoicePaidRequest;
import me.linkmessenger.console.receipts.PaymentInfo;
import me.linkmessenger.console.receipts.PaymentMethod;
import me.linkmessenger.console.receipts.ReceiptKind;
import me.linkmessenger.console.receipts.ReceiptRef;

/**
 * Issues an invoice, then marks it paid ({@code receipts-invoice}). Set {@code LINK_KEY_FILE} to the key file;
 * {@code LINK_API_BASE_URL} is optional.
 *
 * <p>An invoice is a receipt the user pays later. Close it with {@code markInvoicePaid} once the money arrives, or
 * with {@code cancelInvoice}.
 */
public final class ReceiptsInvoice {
    private ReceiptsInvoice() {
    }

    /**
     * Runs the example.
     *
     * @param args unused
     */
    public static void main(String[] args) {
        LinkClient client = Examples.client();

        ReceiptRef invoice = client.receipts().create(CreateReceiptRequest.builder()
            .externalId("invoice-1001")
            .kind(ReceiptKind.INVOICE)
            .phone("+15555550100")
            .currency("USD")
            .locale("en-US")
            .addLine(new Line("Monthly plan", null, 1, 1500, 1500))
            .dueAt(Instant.now().plus(Duration.ofDays(3)))
            .build());
        System.out.println("invoice " + invoice.id() + " state=" + invoice.state());

        // Later, when the payment arrives. Marking it paid again is safe.
        ReceiptRef paid;
        try {
            paid = client.receipts().markInvoicePaid(MarkInvoicePaidRequest.builder()
                .externalId("invoice-1001")
                .payment(new PaymentInfo(PaymentMethod.CARD_ONLINE, "Visa 4242"))
                .build());
        } catch (InvoiceClosedException e) {
            System.err.println("the invoice was cancelled");
            System.exit(1);
            return;
        }
        System.out.println("invoice " + paid.id() + " state=" + paid.state());

        // Or, to withdraw it instead:
        //   client.receipts().cancelInvoice(CancelInvoiceRequest.builder()
        //       .externalId("invoice-1001").reason("Order changed").build());
    }
}
