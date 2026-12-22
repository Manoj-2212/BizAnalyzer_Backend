package com.example.demo.config;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

@Component
public class DataInitializer implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    @Value("${app.admin.password:}")
    private String adminPassword;

    @Value("${app.staff.password:}")
    private String staffPassword;

    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final SaleRepository saleRepository;
    private final PasswordEncoder passwordEncoder;
    private final Random random = new Random(20261211L);

    public DataInitializer(UserRepository userRepository, ProductRepository productRepository,
                           SaleRepository saleRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.productRepository = productRepository;
        this.saleRepository = saleRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        User admin = ensureAccount("admin", User.Role.ADMIN, adminPassword);
        ensureAccount("staff", User.Role.STAFF, staffPassword);
        // Seed once, directly into the application database. Existing business data is never overwritten.
        if (productRepository.count() == 0) seedBusinessCatalog();
        if (saleRepository.count() == 0 && productRepository.count() > 0) seedSales(admin);
    }

    /**
     * Creates the account if it is missing. For the admin, a configured
     * ADMIN_PASSWORD always wins, so changing it on the server and
     * restarting is also the way to recover a lost password.
     */
    private User ensureAccount(String username, User.Role role, String configuredPassword) {
        configuredPassword = configuredPassword == null ? "" : configuredPassword.strip();
        boolean configured = !configuredPassword.isEmpty();
        User existing = userRepository.findByUsername(username).orElse(null);
        if (existing != null) {
            if (role != User.Role.ADMIN) return existing;
            if (!configured) {
                log.warn("ADMIN_PASSWORD is not set, so the '{}' password was left unchanged.", username);
                return existing;
            }
            if (!passwordEncoder.matches(configuredPassword, existing.getPassword())) {
                existing.setPassword(passwordEncoder.encode(configuredPassword));
                log.info("The '{}' password was updated from ADMIN_PASSWORD.", username);
            } else {
                log.info("The '{}' password matches ADMIN_PASSWORD.", username);
            }
            existing.setRole(role);
            existing.setIsActive(true);
            return userRepository.save(existing);
        }
        String password = configuredPassword;
        if (!configured) {
            password = UUID.randomUUID().toString();
            log.warn("Created '{}' with a one-time generated password: {}", username, password);
        }
        User user = new User();
        user.setUsername(username);
        user.setEmail(username + "@bizanalyzer.com");
        user.setPassword(passwordEncoder.encode(password));
        user.setRole(role);
        user.setIsActive(true);
        return userRepository.save(user);
    }

    private void seedBusinessCatalog() {
        Map<String, List<String>> catalog = new LinkedHashMap<>();
        catalog.put("Electronics", Arrays.asList("Smartphones|Samsung Galaxy S25", "Smartphones|Apple iPhone 16", "Smartphones|OnePlus 13", "Laptops|HP Pavilion 15", "Laptops|Dell Inspiron 14", "Laptops|Apple MacBook Air M3", "Tablets|Apple iPad 10th Gen", "Tablets|Samsung Galaxy Tab S9", "Audio|Sony WH-1000XM5 Headphones", "Audio|JBL Flip 6 Speaker", "Wearables|Apple Watch Series 10", "Wearables|Samsung Galaxy Watch 7", "Cameras|Canon EOS R50", "Cameras|Sony Alpha A6400", "Accessories|Logitech MX Master 3S", "Accessories|SanDisk Extreme 1TB SSD"));
        catalog.put("Grocery & Staples", Arrays.asList("Rice|India Gate Basmati Rice 5kg", "Rice|Daawat Rozana Gold Rice 5kg", "Atta|Aashirvaad Shudh Chakki Atta 5kg", "Atta|Fortune Chakki Fresh Atta 5kg", "Cooking Oil|Fortune Sunflower Oil 1L", "Cooking Oil|Saffola Gold Oil 1L", "Pulses|Tata Sampann Toor Dal 1kg", "Pulses|Organic Tattva Moong Dal 1kg", "Spices|Everest Garam Masala 100g", "Spices|MDH Kitchen King 100g", "Dairy|Amul Taaza Milk 1L", "Dairy|Amul Butter 500g", "Beverages|Tata Tea Gold 1kg", "Beverages|Nescafe Classic Coffee 200g", "Snacks|Haldiram's Aloo Bhujia 400g", "Packaged Foods|Maggi 2-Minute Noodles Pack"));
        catalog.put("Clothing", Arrays.asList("Men's Casualwear|Levi's 511 Slim Fit Jeans", "Men's Casualwear|Puma Cotton Polo T-Shirt", "Men's Formalwear|Van Heusen Formal Shirt", "Women's Ethnicwear|Biba Printed Kurta", "Women's Casualwear|W for Woman Palazzo", "Kidswear|Max Kids Cotton T-Shirt", "Winterwear|Monte Carlo Sweater", "Innerwear|Jockey Cotton Briefs", "Accessories|Fastrack Sunglasses", "Accessories|Wildcraft Backpack"));
        catalog.put("Footwear", Arrays.asList("Sports Shoes|Nike Revolution 7 Running Shoes", "Sports Shoes|Adidas Runfalcon 3.0", "Casual Shoes|Puma Smashic Sneakers", "Formal Shoes|Bata Men's Derby Shoes", "Sandals|Crocs Classic Clog", "Women's Footwear|Campus Women's Walking Shoes", "Kids Footwear|Skechers Kids Microspec"));
        catalog.put("Home Appliances", Arrays.asList("Kitchen Appliances|Philips HL7756 Mixer Grinder", "Kitchen Appliances|Prestige Svachh Pressure Cooker 5L", "Kitchen Appliances|Butterfly Rapid 4J Mixer Grinder", "Cooling|Voltas 1.5 Ton 5-Star Split AC", "Cooling|Blue Star 1.5 Ton Inverter AC", "Refrigerators|LG 260L Double Door Refrigerator", "Refrigerators|Samsung 253L Frost Free Refrigerator", "Laundry|IFB 7kg Front Load Washing Machine", "Laundry|Whirlpool 7.5kg Top Load Washer", "Cleaning|Dyson V8 Absolute Vacuum Cleaner", "Water Purifiers|Kent Grand Plus RO", "Fans|Havells Stealth Air Ceiling Fan"));
        catalog.put("Kitchen & Home", Arrays.asList("Cookware|Prestige Omega Deluxe Cookware Set", "Cookware|Hawkins Contura Pressure Cooker 3L", "Dinnerware|Borosil Vision Glass Set", "Storage|Cello Puro Steel Bottle 1L", "Home Decor|Story@Home Cushion Cover Set", "Bedding|Spaces Cotton Bedsheet King", "Lighting|Philips 9W LED Bulb Pack", "Cleaning|Lizol Disinfectant Floor Cleaner 2L", "Furniture|Nilkamal Plastic Chair", "Furniture|Wakefit Orthopedic Mattress"));
        catalog.put("Personal Care", Arrays.asList("Hair Care|Dove Intense Repair Shampoo 650ml", "Hair Care|L'Oreal Paris Total Repair Conditioner", "Skin Care|Nivea Soft Moisturizer 200ml", "Skin Care|Cetaphil Gentle Skin Cleanser", "Oral Care|Colgate Strong Teeth Toothpaste", "Oral Care|Oral-B Pro 3 Electric Toothbrush", "Grooming|Philips OneBlade Trimmer", "Bath & Body|Dove Deeply Nourishing Body Wash"));
        catalog.put("Beauty & Cosmetics", Arrays.asList("Makeup|Maybelline Fit Me Foundation", "Makeup|Lakme 9to5 Primer + Matte Lip Color", "Fragrance|Fogg Scent Xpressio Deodorant", "Fragrance|The Man Company Blanc EDP", "Beauty Tools|VEGA Hair Dryer", "Nail Care|Lakme True Wear Nail Color"));
        catalog.put("Health & Wellness", Arrays.asList("Fitness|Boldfit Resistance Bands Set", "Fitness|Cultsport Yoga Mat", "Health Devices|Dr Trust Digital BP Monitor", "Health Devices|Accu-Chek Active Glucometer", "Supplements|MuscleBlaze Biozyme Whey Protein 1kg", "First Aid|Dettol Antiseptic Liquid 500ml"));
        catalog.put("Stationery & Office", Arrays.asList("Notebooks|Classmate Pulse Notebook  long book", "Writing|Cello Butterflow Ball Pen Pack", "Writing|Parker Vector Standard Pen", "Office Supplies|Kangaro Stapler HD-10", "Paper|JK Copier A4 Paper Ream", "Art Supplies|Camlin Water Colour Cakes", "Electronics|HP LaserJet MFP Printer", "Office Furniture|Green Soul Jupiter Office Chair"));
        catalog.put("Books & Media", Arrays.asList("Fiction|The Alchemist by Paulo Coelho", "Fiction|The Silent Patient by Alex Michaelides", "Business|Atomic Habits by James Clear", "Business|The Psychology of Money by Morgan Housel", "Academic|Let Us C by Yashavant Kanetkar", "Academic|Database System Concepts by Silberschatz"));
        catalog.put("Sports & Outdoors", Arrays.asList("Cricket|SG RSD Xtreme Cricket Bat", "Cricket|Kookaburra Cricket Ball", "Badminton|Yonex Astrox 99 Play Racket", "Football|Nivia Storm Football", "Fitness|Decathlon Domyos Dumbbell Set", "Outdoor|Wildcraft  Rucksack 45L"));
        catalog.put("Automotive", Arrays.asList("Car Accessories|3M Car Care Kit", "Car Accessories|Bosch High Pressure Washer", "Two Wheeler|Steelbird SBA-1 Helmet", "Lubricants|Castrol Power1 4T Engine Oil", "Tyres|MRF Zapper Tyre", "Tools|Michelin Digital Tyre Inflator"));
        catalog.put("Hardware & Electrical", Arrays.asList("Power Tools|Bosch GSB 600 Impact Drill", "Power Tools|Stanley 8m Measuring Tape", "Electrical|Havells 16A Modular Switch", "Electrical|Anchor Roma Switchboard", "Plumbing|Astral PVC Pipe 1m", "Safety|3M N95 Respirator Pack"));
        catalog.put("Toys & Baby", Arrays.asList("Building Sets|LEGO Classic Medium Creative Brick Box", "Educational Toys|Smartivity DIY STEM Kit", "Dolls|Barbie Dreamtopia Doll", "Baby Care|Pampers Premium Care Diapers", "Baby Care|Himalaya Baby Lotion 200ml", "Outdoor Toys|Nerf Elite 2.0 Blaster"));
        catalog.put("Pet Supplies", Arrays.asList("Dog Food|Pedigree Adult Chicken & Vegetables 3kg", "Cat Food|Whiskas Ocean Fish 1.2kg", "Pet Accessories|Drools Stainless Steel Pet Bowl", "Pet Care|Himalaya Erina EP Shampoo"));
        catalog.put("Luggage & Travel", Arrays.asList("Luggage|Safari Pentagon 55cm Trolley", "Luggage|American Tourister Ivy Spinner", "Travel Accessories|Skybags Brat Backpack", "Travel Accessories|Swiss Military Travel Adapter"));

        String[] brands = {"Samsung","Apple","OnePlus","HP","Dell","Sony","JBL","Philips","Prestige","Amul","Tata","Aashirvaad","Fortune","Puma","Nike","Adidas","Bata","Levi's","Biba","Havells","LG","Bosch","Borosil","Nivea","Dove","Maybelline","Classmate","Yonex","MRF","Pampers"};
        String[] suppliers = {"Metro Cash & Carry Hyderabad","Reliance Retail Wholesale","Vijayawada Distributors","Croma Business Supply","Sree Balaji Traders","South India FMCG Distributors","Agarwal Electronics Wholesale","Bharat Lifestyle Distributors","National Book House Supply","Deccan General Suppliers"};
        List<Product> products = new ArrayList<>(); int sequence = 1;
        for (Map.Entry<String,List<String>> group : catalog.entrySet()) {
            for (String entry : group.getValue()) {
                String[] parts = entry.split("\\|",2);
                for (int variant=0; variant<Math.max(1, (500 / catalog.values().stream().mapToInt(List::size).sum())); variant++) {
                    Product p = new Product(); p.setCategory(group.getKey()); p.setSubcategory(parts[0]);
                    p.setName(parts[1] + (variant == 0 ? "" : " - " + (variant+1)));
                    p.setBrand(brands[(sequence*7)%brands.length]); p.setSupplier(suppliers[(sequence*3)%suppliers.length]);
                    double base = group.getKey().equals("Electronics") || group.getKey().equals("Home Appliances") ? 900 + random.nextInt(85000) :
                        group.getKey().equals("Grocery & Staples") ? 20 + random.nextInt(1800) : 120 + random.nextInt(12000);
                    BigDecimal cost = BigDecimal.valueOf(base).setScale(2,RoundingMode.HALF_UP);
                    p.setCostPrice(cost); p.setSellingPrice(cost.multiply(BigDecimal.valueOf(1.12 + random.nextDouble()*0.48)).setScale(2,RoundingMode.HALF_UP));
                    p.setSku(String.format("BA-%03d-%05d", sequence%1000, sequence)); p.setUnit(group.getKey().equals("Grocery & Staples") ? "pack" : "pcs");
                    p.setDescription(parts[1] + " | " + parts[0] + " | Retail inventory item"); p.setLowStockThreshold(5 + random.nextInt(26));
                    p.setStockQuantity(25 + random.nextInt(180)); p.setActive(true);
                    if (group.getKey().equals("Grocery & Staples") || group.getKey().equals("Personal Care")) p.setExpiryDate(LocalDate.now().plusDays(20 + random.nextInt(700)));
                    products.add(p); sequence++;
                }
            }
        }
        // Expand the named catalogue to 500 distinct, plausible pack/size variants.
        List<Product> baseProducts = new ArrayList<>(products);
        int baseCount = products.size();
        String[] variants = {"500g Pack","1kg Pack","2kg Pack","5kg Pack","Small","Medium","Large","Standard Edition","Premium Edition","2026 Edition"};
        int idx = 0;
        while (products.size() < 500) {
            Product source = baseProducts.get(idx++ % baseCount); Product p = new Product();
            p.setCategory(source.getCategory()); p.setSubcategory(source.getSubcategory()); p.setBrand(source.getBrand()); p.setSupplier(source.getSupplier());
            p.setName(source.getName() + " - " + variants[(idx-1)%variants.length]); p.setDescription(source.getDescription());
            p.setCostPrice(source.getCostPrice().multiply(BigDecimal.valueOf(0.72 + random.nextDouble()*0.7)).setScale(2,RoundingMode.HALF_UP));
            p.setSellingPrice(p.getCostPrice().multiply(BigDecimal.valueOf(1.15 + random.nextDouble()*0.45)).setScale(2,RoundingMode.HALF_UP));
            p.setSku(String.format("BA-%03d-%05d", 900 + idx%100, sequence++)); p.setUnit(source.getUnit()); p.setLowStockThreshold(5+random.nextInt(26)); p.setStockQuantity(30+random.nextInt(150)); p.setActive(true); p.setExpiryDate(source.getExpiryDate()); products.add(p);
        }
        // Explicitly represent every operational stock state.
        for (int i=0;i<products.size();i++) {
            Product p=products.get(i);
            if (i<50) p.setStockQuantity(0);
            else if (i<125) p.setStockQuantity(1+random.nextInt(Math.max(1,p.getLowStockThreshold()/3)));
            else if (i<200) p.setStockQuantity(Math.max(1,p.getLowStockThreshold()-1-random.nextInt(2)));
            else if (i<450) p.setStockQuantity(p.getLowStockThreshold()+5+random.nextInt(100));
            else p.setStockQuantity(p.getLowStockThreshold()*5+random.nextInt(300));
        }
        productRepository.saveAll(products);
    }

    private void seedSales(User admin) {
        List<Product> products = productRepository.findAll(); if (products.isEmpty()) return;
        String[] names={"Aarav Sharma","Ananya Reddy","Rahul Verma","Priya Nair","Ishaan Gupta","Meera Iyer","Arjun Rao","Diya Patel","Kabir Khan","Saanvi Das","Vikram Joshi","Nisha Kapoor","Rohan Mehta","Aditi Menon","Karthik Rao","Sneha Shah","Aditya Kulkarni","Pooja Singh","Varun Reddy","Neha Jain","Siddharth Bose","Ira Malhotra","Manav Pillai","Tara Chawla"};
        Sale.PaymentMethod[] methods=Sale.PaymentMethod.values(); List<Sale> batch=new ArrayList<>();
        for(int i=0;i<1200;i++) {
            Sale sale=new Sale(); sale.setInvoiceNumber(String.format("CATALOG-%d-%05d", i<600?2025:2026, i+1)); sale.setCreatedBy(admin);
            sale.setCustomerName(names[random.nextInt(names.length)]); sale.setCustomerPhone("9"+(100000000+random.nextInt(899999999)));
            LocalDate date = i<600 ? LocalDate.of(2025,1,1).plusDays(random.nextInt(365)) : LocalDate.of(2026,1,1).plusDays(random.nextInt(344));
            sale.setSaleDate(date.atTime(9+random.nextInt(12),random.nextInt(60))); sale.setPaymentMethod(methods[random.nextInt(methods.length)]);
            sale.setDiscountPercent(BigDecimal.valueOf(random.nextInt(16))); sale.setTaxPercent(BigDecimal.valueOf(5+random.nextInt(4)*3));
            List<SaleItem> items=new ArrayList<>(); Set<Long> used=new HashSet<>(); BigDecimal subtotal=BigDecimal.ZERO, profit=BigDecimal.ZERO;
            int count=1+random.nextInt(4);
            for(int j=0;j<count;j++) {
                Product product=products.get(random.nextInt(products.size())); if(!used.add(product.getId())) continue;
                int qty=1+random.nextInt(3); BigDecimal line=product.getSellingPrice().multiply(BigDecimal.valueOf(qty));
                SaleItem item=new SaleItem(); item.setSale(sale); item.setProduct(product); item.setQuantity(qty); item.setUnitPrice(product.getSellingPrice()); item.setCostPrice(product.getCostPrice()); item.setLineTotal(line);
                BigDecimal lineProfit=product.getSellingPrice().subtract(product.getCostPrice()).multiply(BigDecimal.valueOf(qty)); item.setLineProfit(lineProfit); items.add(item); subtotal=subtotal.add(line); profit=profit.add(lineProfit);
            }
            BigDecimal discount=subtotal.multiply(sale.getDiscountPercent()).divide(BigDecimal.valueOf(100),2,RoundingMode.HALF_UP);
            BigDecimal taxable=subtotal.subtract(discount); BigDecimal tax=taxable.multiply(sale.getTaxPercent()).divide(BigDecimal.valueOf(100),2,RoundingMode.HALF_UP);
            sale.setItems(items); sale.setSubtotal(subtotal); sale.setDiscountAmount(discount); sale.setTaxAmount(tax); sale.setTotalAmount(taxable.add(tax)); sale.setProfit(profit.subtract(discount)); sale.setStatus(Sale.SaleStatus.COMPLETED); sale.setIsDeleted(false); batch.add(sale);
        }
        saleRepository.saveAll(batch);
    }
}
