import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class DatabaseManager {
    private static final String URL = "jdbc:sqlite:ecommerce.db";

    // Force-load driver and return connection
    public static Connection getConnection() throws SQLException {
        try {
            Class.forName("org.sqlite.JDBC"); // helps on some Windows/OneDrive setups
        } catch (ClassNotFoundException ignored) {}
        return DriverManager.getConnection(URL);
    }

    // Create required tables
    public static void createTables() {
        String createProducts =
            "CREATE TABLE IF NOT EXISTS products (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
            "name TEXT NOT NULL, " +
            "category TEXT, " +
            "price REAL, " +
            "stock INTEGER)";

        String createBuyers =
            "CREATE TABLE IF NOT EXISTS buyers (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
            "name TEXT, phone TEXT, email TEXT)";

        String createPurchases =
            "CREATE TABLE IF NOT EXISTS purchases (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
            "buyer_id INTEGER, product_id INTEGER, quantity INTEGER, date TEXT, " +
            "FOREIGN KEY(buyer_id) REFERENCES buyers(id), " +
            "FOREIGN KEY(product_id) REFERENCES products(id))";

        try (Connection conn = getConnection(); Statement st = conn.createStatement()) {
            st.execute(createProducts);
            st.execute(createBuyers);
            st.execute(createPurchases);
            System.out.println("Database tables ready.");
        } catch (SQLException e) {
            System.out.println("Table creation failed: " + e.getMessage());
        }
    }

    // Add product to DB
    public static void addProduct(String name, String category, double price, int stock) {
        String sql = "INSERT INTO products(name,category,price,stock) VALUES(?,?,?,?)";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.setString(2, category);
            ps.setDouble(3, price);
            ps.setInt(4, stock);
            ps.executeUpdate();
            System.out.println("Product added.");
        } catch (SQLException e) {
            System.out.println("Add product failed: " + e.getMessage());
        }
    }

    // Get all products
    public static List<Product> getAllProducts() {
        List<Product> list = new ArrayList<>();
        String sql = "SELECT * FROM products";
        try (Connection conn = getConnection(); Statement st = conn.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                list.add(new Product(rs.getInt("id"), rs.getString("name"),
                        rs.getString("category"), rs.getDouble("price"), rs.getInt("stock")));
            }
        } catch (SQLException e) {
            System.out.println("Get products failed: " + e.getMessage());
        }
        return list;
    }

    // Get product by id
    public Product getProductById(int id) {
        String sql = "SELECT * FROM products WHERE id=?";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new Product(rs.getInt("id"), rs.getString("name"),
                            rs.getString("category"), rs.getDouble("price"), rs.getInt("stock"));
                }
            }
        } catch (SQLException e) {
            System.out.println("Get product failed: " + e.getMessage());
        }
        return null;
    }

    // Update stock for a product
    public static boolean updateStock(int productId, int newStock) {
        String sql = "UPDATE products SET stock=? WHERE id=?";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, newStock);
            ps.setInt(2, productId);
            int updated = ps.executeUpdate();
            return updated > 0;
        } catch (SQLException e) {
            System.out.println("Update stock failed: " + e.getMessage());
            return false;
        }
    }

    // Delete product
    public static boolean deleteProduct(int productId) {
        String sql = "DELETE FROM products WHERE id=?";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, productId);
            int deleted = ps.executeUpdate();
            return deleted > 0;
        } catch (SQLException e) {
            System.out.println("Delete failed: " + e.getMessage());
            return false;
        }
    }

    // Create buyer record and return generated buyer id
    public static int insertBuyer(Buyer b) throws SQLException {
        String sql = "INSERT INTO buyers(name,phone,email) VALUES(?,?,?)";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, b.getName());
            ps.setString(2, b.getPhone());
            ps.setString(3, b.getEmail());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) return keys.getInt(1);
            }
        }
        return -1;
    }

    // Insert purchase record
    public static void insertPurchase(int buyerId, int productId, int qty, String date) throws SQLException {
        String sql = "INSERT INTO purchases(buyer_id,product_id,quantity,date) VALUES(?,?,?,?)";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, buyerId);
            ps.setInt(2, productId);
            ps.setInt(3, qty);
            ps.setString(4, date);
            ps.executeUpdate();
        }
    }

    // Process full transaction: verify stock, reduce stock, insert buyer and purchase rows within one DB transaction
    public static boolean processTransaction(Buyer buyer, java.util.Map<Integer,Integer> items) {
        // items: productId -> qty
        String selectSql = "SELECT stock FROM products WHERE id=?";
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            // verify stock
            for (var e : items.entrySet()) {
                try (PreparedStatement ps = conn.prepareStatement(selectSql)) {
                    ps.setInt(1, e.getKey());
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            System.out.println("Product id " + e.getKey() + " not found.");
                            return false;
                        }
                        int stock = rs.getInt("stock");
                        if (stock < e.getValue()) {
                            conn.rollback();
                            System.out.println("Insufficient stock for product id " + e.getKey());
                            return false;
                        }
                    }
                }
            }

            // insert buyer
            int buyerId;
            String insertBuyer = "INSERT INTO buyers(name,phone,email) VALUES(?,?,?)";
            try (PreparedStatement ps = conn.prepareStatement(insertBuyer, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, buyer.getName());
                ps.setString(2, buyer.getPhone());
                ps.setString(3, buyer.getEmail());
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) buyerId = keys.getInt(1);
                    else throw new SQLException("Failed to get buyer id");
                }
            }

            // reduce stock and insert purchases
            String updateStock = "UPDATE products SET stock=? WHERE id=?";
            String insertPurchase = "INSERT INTO purchases(buyer_id,product_id,quantity,date) VALUES(?,?,?,?)";
            String now = java.time.LocalDateTime.now().toString();

            for (var e : items.entrySet()) {
                int pid = e.getKey();
                int qty = e.getValue();

                // get current stock
                int currentStock = 0;
                try (PreparedStatement ps = conn.prepareStatement(selectSql)) {
                    ps.setInt(1, pid);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) currentStock = rs.getInt("stock");
                    }
                }

                try (PreparedStatement psu = conn.prepareStatement(updateStock)) {
                    psu.setInt(1, currentStock - qty);
                    psu.setInt(2, pid);
                    psu.executeUpdate();
                }

                try (PreparedStatement psi = conn.prepareStatement(insertPurchase)) {
                    psi.setInt(1, buyerId);
                    psi.setInt(2, pid);
                    psi.setInt(3, qty);
                    psi.setString(4, now);
                    psi.executeUpdate();
                }
            }

            conn.commit();
            conn.setAutoCommit(true);
            return true;

        } catch (SQLException e) {
            System.out.println("Transaction failed: " + e.getMessage());
            return false;
        }
    }

    // Get purchase history (simple join)
    public static void printPurchaseHistory() {
        String sql = "SELECT p.id, b.name AS buyer, b.phone, pr.name AS product, p.quantity, p.date " +
                     "FROM purchases p " +
                     "LEFT JOIN buyers b ON p.buyer_id = b.id " +
                     "LEFT JOIN products pr ON p.product_id = pr.id " +
                     "ORDER BY p.date DESC";
        try (Connection conn = getConnection(); Statement st = conn.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            System.out.println("\nID | Buyer | Phone | Product | Qty | Date");
            System.out.println("-----------------------------------------------------------");
            while (rs.next()) {
                System.out.println(rs.getInt("id") + " | " + rs.getString("buyer") + " | " +
                        rs.getString("phone") + " | " + rs.getString("product") + " | " +
                        rs.getInt("quantity") + " | " + rs.getString("date"));
            }
        } catch (SQLException e) {
            System.out.println("Failed to fetch history: " + e.getMessage());
        }
    }
}
