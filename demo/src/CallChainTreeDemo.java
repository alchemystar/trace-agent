import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class CallChainTreeDemo {

    private static final Random RANDOM = new Random();

    public static void main(String[] args) {
        DemoNode root = submitOrder("u-1001", "order-20260306");
        printRoot(root);
    }

    private static DemoNode submitOrder(String userId, String orderId) {
        DemoNode node = DemoNode.start("OrderController.submitOrder");
        try {
            node.addChild(auth(userId));
            node.addChild(placeOrder(orderId));
        } catch (RuntimeException ex) {
            node.error = ex.getClass().getSimpleName() + ": " + ex.getMessage();
        } finally {
            node.finish();
        }
        return node;
    }

    private static DemoNode auth(String userId) {
        DemoNode node = DemoNode.start("AuthService.authorize");
        try {
            node.addChild(parseToken());
            node.addChild(verifySignature());
            node.addChild(loadPermission(userId));
        } catch (RuntimeException ex) {
            node.error = ex.getClass().getSimpleName() + ": " + ex.getMessage();
            throw ex;
        } finally {
            node.finish();
        }
        return node;
    }

    private static DemoNode parseToken() {
        DemoNode node = DemoNode.start("TokenService.parse");
        sleep(5, 15);
        node.finish();
        return node;
    }

    private static DemoNode verifySignature() {
        DemoNode node = DemoNode.start("SignatureService.verify");
        sleep(2, 10);
        node.finish();
        return node;
    }

    private static DemoNode loadPermission(String userId) {
        DemoNode node = DemoNode.start("PermissionService.load");
        sleep(3, 12);
        if (userId == null || userId.isEmpty()) {
            RuntimeException ex = new IllegalArgumentException("missing user id");
            node.error = ex.getClass().getSimpleName() + ": " + ex.getMessage();
            node.finish();
            throw ex;
        }
        node.finish();
        return node;
    }

    private static DemoNode placeOrder(String orderId) {
        DemoNode node = DemoNode.start("OrderService.placeOrder");
        try {
            node.addChild(pricing());
            node.addChild(lockStock(orderId));
            node.addChild(chargeWithRetry(orderId));
            node.addChild(sendNotification(orderId));
        } catch (RuntimeException ex) {
            node.error = ex.getClass().getSimpleName() + ": " + ex.getMessage();
            throw ex;
        } finally {
            node.finish();
        }
        return node;
    }

    private static DemoNode pricing() {
        DemoNode node = DemoNode.start("PricingService.calculate");
        node.addChild(applyDiscount());
        node.addChild(computeTax());
        node.finish();
        return node;
    }

    private static DemoNode applyDiscount() {
        DemoNode node = DemoNode.start("DiscountService.apply");
        sleep(4, 12);
        node.finish();
        return node;
    }

    private static DemoNode computeTax() {
        DemoNode node = DemoNode.start("TaxService.compute");
        sleep(3, 9);
        node.finish();
        return node;
    }

    private static DemoNode lockStock(String orderId) {
        DemoNode node = DemoNode.start("InventoryService.lockStock");
        sleep(6, 15);
        if (orderId == null) {
            RuntimeException ex = new IllegalStateException("order id missing");
            node.error = ex.getClass().getSimpleName() + ": " + ex.getMessage();
            node.finish();
            throw ex;
        }
        node.finish();
        return node;
    }

    private static DemoNode chargeWithRetry(String orderId) {
        DemoNode node = DemoNode.start("PaymentService.charge");
        RuntimeException firstError = new RuntimeException("payment gateway timeout");

        DemoNode attempt1 = DemoNode.start("PaymentGateway.charge#attempt1");
        sleep(8, 16);
        attempt1.error = firstError.getClass().getSimpleName() + ": " + firstError.getMessage();
        attempt1.finish();
        node.addChild(attempt1);

        DemoNode attempt2 = DemoNode.start("PaymentGateway.charge#attempt2");
        sleep(5, 14);
        attempt2.finish();
        node.addChild(attempt2);

        if (orderId.contains("fail")) {
            RuntimeException ex = new RuntimeException("payment failed");
            node.error = ex.getClass().getSimpleName() + ": " + ex.getMessage();
            node.finish();
            throw ex;
        }

        node.finish();
        return node;
    }

    private static DemoNode sendNotification(String orderId) {
        DemoNode node = DemoNode.start("NotifyService.send");
        sleep(3, 10);
        if (orderId.length() < 3) {
            RuntimeException ex = new RuntimeException("invalid order id");
            node.error = ex.getClass().getSimpleName() + ": " + ex.getMessage();
            node.finish();
            throw ex;
        }
        node.finish();
        return node;
    }

    private static void printRoot(DemoNode root) {
        System.out.println(formatLine(root));
        for (int i = 0; i < root.children.size(); i++) {
            printNode(root.children.get(i), "", i == root.children.size() - 1);
        }
    }

    private static void printNode(DemoNode node, String prefix, boolean last) {
        System.out.println(prefix + (last ? "`-- " : "|-- ") + formatLine(node));

        String nextPrefix = prefix + (last ? "    " : "|   ");
        for (int i = 0; i < node.children.size(); i++) {
            printNode(node.children.get(i), nextPrefix, i == node.children.size() - 1);
        }
    }

    private static String formatLine(DemoNode node) {
        String line = node.method + " " + String.format("%.2fms", node.costMs());
        if (node.error != null) {
            line += " [ERR: " + node.error + "]";
        }
        return line;
    }

    private static void sleep(int minMs, int maxMs) {
        int cost = minMs + RANDOM.nextInt(Math.max(1, maxMs - minMs + 1));
        try {
            Thread.sleep(cost);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }

    private static final class DemoNode {
        private final String method;
        private final long startNs;
        private final List<DemoNode> children = new ArrayList<DemoNode>();

        private long endNs;
        private String error;

        private DemoNode(String method, long startNs) {
            this.method = method;
            this.startNs = startNs;
        }

        static DemoNode start(String method) {
            return new DemoNode(method, System.nanoTime());
        }

        void addChild(DemoNode child) {
            children.add(child);
        }

        void finish() {
            this.endNs = System.nanoTime();
        }

        double costMs() {
            return (endNs - startNs) / 1_000_000.0;
        }
    }
}
