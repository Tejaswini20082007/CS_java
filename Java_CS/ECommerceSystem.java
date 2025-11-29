import java.util.List;
import java.util.Map;
import java.util.Scanner;

public class ECommerceSystem {
    private static final Scanner sc = new Scanner(System.in);

    public static void main(String[] args) {
        DatabaseManager.createTables();

        while (true) {
            showMenu();
            int choice = readInt();

            switch (choice) {
                case 1: addProductFlow(); break;
                case 2: viewAllProducts(); break;
                case 3: searchProduct(); break;
                case 4: updateProductStock(); break;
                case 5: viewAvailableProducts(); break;
                case 6: deleteProduct(); break;
                case 7: processCustomerPurchase(); break;
                case 8: DatabaseManager.printPurchaseHistory(); break;
                case 9: System.out.println("Exiting..."); System.exit(0); break;
                default: System.out.println("Invalid choice."); break;
            }
        }
    }

    private static void showMenu() {
        System.out.println("\n==============================");
        System.out.println("   E–COMMERCE ADMIN PANEL");
        System.out.println("==============================");
        System.out.println("1. Add Product");
        System.out.println("2. View All Products");
        System.out.println("3. Search Product by ID");
        System.out.println("4. Update Product Quantity");
        System.out.println("5. View Available Products");
        System.out.println("6. Delete Product");
        System.out.println("7. Process Customer Purchase (multi-product)");
        System.out.println("8. View Purchase History");
        System.out.println("9. Exit");
        System.out.print("Enter choice: ");
    }

    private static int readInt() {
        while (!sc.hasNextInt()) {
            sc.next(); System.out.print("Enter a number: ");
        }
        int val = sc.nextInt(); sc.nextLine(); return val;
    }

    private static double readDouble() {
        while (!sc.hasNextDouble()) {
            sc.next(); System.out.print("Enter a number: ");
        }
        double v = sc.nextDouble(); sc.nextLine(); return v;
    }

    private static void addProductFlow() {
        System.out.print("Name: "); String name = sc.nextLine();
        System.out.print("Category (E for Electronics / C for Clothing / other): ");
        String catKey = sc.nextLine().trim();
        System.out.print("Price: "); double price = readDouble();
        System.out.print("Stock count: "); int stock = readInt();

        String category;
        if (catKey.equalsIgnoreCase("E")) category = "Electronics";
        else if (catKey.equalsIgnoreCase("C")) category = "Clothing";
        else category = catKey.isEmpty() ? "General" : catKey;

        DatabaseManager.addProduct(name, category, price, stock);
    }

    private static void viewAllProducts() {
        List<Product> list = DatabaseManager.getAllProducts();
        System.out.println("\nID | Name | Category | Price | Stock");
        System.out.println("-------------------------------------------");
        for (Product p : list) System.out.println(p);
    }

    private static void viewAvailableProducts() {
        viewAllProducts(); // same - all products show stock
    }

    private static void searchProduct() {
        System.out.print("Enter product id: ");
        int id = readInt();
        DatabaseManager db = new DatabaseManager();
        Product p = db.getProductById(id);
        if (p == null) System.out.println("Product not found.");
        else System.out.println("Found: " + p);
    }

    private static void updateProductStock() {
        System.out.print("Product id: "); int id = readInt();
        System.out.print("New stock count: "); int stock = readInt();
        boolean ok = DatabaseManager.updateStock(id, stock);
        System.out.println(ok ? "Stock updated." : "Update failed.");
    }

    private static void deleteProduct() {
        System.out.print("Product id to delete: "); int id = readInt();
        boolean ok = DatabaseManager.deleteProduct(id);
        System.out.println(ok ? "Deleted." : "Delete failed.");
    }

    private static void processCustomerPurchase() {
        DatabaseManager db = new DatabaseManager();
        Cart cart = new Cart();
        System.out.println("---- Build purchase (enter product id and qty). Enter 0 to finish ----");

        while (true) {
            System.out.print("Product id (0 to finish): ");
            int pid = readInt();
            if (pid == 0) break;
            Product p = db.getProductById(pid);
            if (p == null) {
                System.out.println("Invalid product id.");
                continue;
            }
            System.out.println("Selected: " + p.getName() + " (stock: " + p.getStock() + ")");
            System.out.print("Quantity: ");
            int qty = readInt();
            if (qty <= 0) { System.out.println("Quantity must be >0."); continue; }
            if (qty > p.getStock()) { System.out.println("Not enough stock. Available: " + p.getStock()); continue; }
            cart.add(pid, qty);
            System.out.println("Added to cart.");
        }

        if (cart.isEmpty()) { System.out.println("No items selected."); return; }

        System.out.println("\nCart summary:");
        System.out.println(cart.summary(db));
        System.out.print("\nProceed to record buyer and complete purchase? (y/n): ");
        String c = sc.nextLine().trim();
        if (!c.equalsIgnoreCase("y")) { System.out.println("Purchase cancelled."); return; }

        System.out.print("Buyer name: "); String bname = sc.nextLine();
        System.out.print("Buyer phone: "); String phone = sc.nextLine();
        System.out.print("Buyer email (optional): "); String email = sc.nextLine();

        Buyer buyer = new Buyer(bname, phone, email);
        boolean ok = DatabaseManager.processTransaction(buyer, cart.getItems());
        if (ok) {
            System.out.println("Purchase completed and recorded.");
            cart.clear();
        } else {
            System.out.println("Purchase failed.");
        }
    }
}
