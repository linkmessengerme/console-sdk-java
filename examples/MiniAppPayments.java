import java.nio.file.Path;
import me.linkmessenger.console.LinkClient;
import me.linkmessenger.console.payments.CancelOrderRequest;
import me.linkmessenger.console.payments.CancelOrderResponse;
import me.linkmessenger.console.payments.CreateOrderRequest;
import me.linkmessenger.console.payments.CreateOrderResponse;
import me.linkmessenger.console.payments.CreateOrderResultCode;
import me.linkmessenger.console.payments.GetOrderByMerchantReferenceRequest;
import me.linkmessenger.console.payments.GetOrderRequest;
import me.linkmessenger.console.payments.GetOrderResponse;
import me.linkmessenger.console.payments.PaymentTerms;
import me.linkmessenger.console.payments.ProductKind;
import me.linkmessenger.console.payments.ProductSnapshot;
import me.linkmessenger.console.payments.TestOutcome;

/** Test-only merchant lifecycle; does not run native checkout or grant goods. */
public final class MiniAppPayments {
    private MiniAppPayments() {
    }

    /**
     * Runs the example.
     *
     * @param args unused
     */
    public static void main(String[] args) {
        LinkClient client = LinkClient.fromFile(Path.of(Examples.required("LINK_TEST_KEY_FILE")));
        if (!"test".equals(client.credentialsInfo().environment())) {
            System.err.println("this example requires Test credentials");
            System.exit(2);
        }
        // Persist these operation UUIDs and the entire request in your backend before the first call.
        // Reuse them unchanged when rerunning after a lost response.
        String appId = Examples.required("LINK_APP_ID");
        CreateOrderRequest request = CreateOrderRequest.builder()
            .appId(appId)
            .operationId(Examples.required("LINK_CREATE_OPERATION_ID"))
            .merchantOrderId(Examples.required("LINK_MERCHANT_ORDER_ID"))
            // Obtain from an authenticated, verified Mini App backend session, never an arbitrary buyer
            // identity supplied by Mini App JavaScript.
            .buyerSub(Examples.required("LINK_VERIFIED_BUYER_SUB"))
            .product(new ProductSnapshot("coins-100", 1, "100 coins", ProductKind.CONSUMABLE))
            .payment(new PaymentTerms(1250, Examples.required("LINK_PAYMENT_CURRENCY"),
                Examples.required("LINK_PAYMENT_METHOD")))
            .testOutcome(TestOutcome.SUCCESS)
            .build();
        String cancelOperationId = Examples.required("LINK_CANCEL_OPERATION_ID");
        if (cancelOperationId.equals(request.getOperationId())) {
            System.err.println("use distinct persisted UUIDs for create and cancel");
            System.exit(2);
        }
        CreateOrderResponse created = client.payments().createOrder(request);
        if (!created.result().equals(CreateOrderResultCode.OK)) {
            System.err.println("business result: " + created.result());
            System.exit(1);
        }
        String orderId = created.checkout().order().orderId();
        GetOrderResponse current = client.payments().getOrder(GetOrderRequest.builder()
            .appId(appId).orderId(orderId).build());
        String found = client.payments().getOrderByMerchantReference(GetOrderByMerchantReferenceRequest.builder()
            .appId(appId).merchantOrderId(request.getMerchantOrderId()).build()).order().orderId();
        if (!found.equals(orderId)) {
            System.err.println("merchant reference mismatch");
            System.exit(1);
        }
        CancelOrderResponse cancelled = client.payments().cancelOrder(CancelOrderRequest.builder()
            .appId(appId).orderId(orderId).operationId(cancelOperationId).build());
        System.out.println("order=" + orderId + " status=" + current.order().status()
            + " cancel_result=" + cancelled.result());
        // recordFulfillment is shown in README.md. Call it only after PAID and an idempotent item grant plus a
        // durable receipt committed in your own database.
    }
}
