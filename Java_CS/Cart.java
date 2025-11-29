import java.util.LinkedHashMap;
import java.util.Map;

public class Cart {
    // preserve insertion order with LinkedHashMap (productId -> qty)
    private LinkedHashMap<Integer, Integer> items = new LinkedHashMap<>();

    public void add(int productId, int qty) {
        items.put(productId, items.getOrDefault(productId, 0) + qty);
    }

    public void remove(int productId) {
        items.remove(productId);
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }

    public Map<Integer, Integer> getItems() {
        return items;
    }

    public void clear() {
        items.clear();
    }

    public String summary(DatabaseManager db) {
        StringBuilder sb = new StringBuilder();
        double total = 0;
        for (Map.Entry<Integer, Integer> e : items.entrySet()) {
            Product p = db.getProductById(e.getKey());
            if (p != null) {
                int q = e.getValue();
                double line = p.getPrice() * q;
                sb.append(p.getName()).append(" x").append(q).append(" = ₹").append(line).append("\n");
                total += line;
            }
        }
        sb.append("Total = ₹").append(total);
        return sb.toString();
    }

    public double calculateTotal(DatabaseManager db) {
        double total = 0;
        for (Map.Entry<Integer, Integer> e : items.entrySet()) {
            Product p = db.getProductById(e.getKey());
            if (p != null) total += p.getPrice() * e.getValue();
        }
        return total;
    }
}
