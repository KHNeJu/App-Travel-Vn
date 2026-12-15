package vn.travelvn.app;

import java.util.List;

final class RegionalGuide {
    record Specialty(String name, String price, String note) {}
    record StayEstimate(String budgetRange, String hotelRange, String areaTip) {}
    record AreaGuide(List<Specialty> specialties, StayEstimate stay) {}
    record PlaceHint(String subtitle, String priceRange) {}
    record MenuItem(String name, String price) {}
    record PlaceDetail(String summary, String hoursHint, String menuHeading, List<MenuItem> items) {}
    record TripCostEstimate(long lodging, long food, long activities, long total, long perPerson, int rooms, int nights) {}

    /**
     * Dự toán chi phí tham khảo tự động cho cả chuyến dựa trên điểm đến, số ngày và số người.
     */
    static TripCostEstimate estimateTripCost(String area, int days, int people) {
        int safeDays = Math.max(1, days);
        int safePeople = Math.max(1, people);
        int nights = Math.max(0, safeDays - 1);
        int rooms = (safePeople + 1) / 2;

        String key = PlaceFeed.areaKey(area == null ? "" : area);
        long roomPerNight;
        long foodPerPersonDay;
        long actPerPersonDay;

        switch (key) {
            case "phu quoc", "kien giang", "ha noi", "tp. ho chi minh", "nha trang", "khanh hoa",
                    "da nang", "hoi an", "quang nam", "quang ninh", "ba ria - vung tau" -> {
                roomPerNight = 750_000L;
                foodPerPersonDay = 300_000L;
                actPerPersonDay = 200_000L;
            }
            case "da lat", "lam dong", "sa pa", "lao cai", "hue", "ninh binh", "mui ne", "binh thuan",
                    "quy nhon", "binh dinh", "vinh phuc" -> {
                roomPerNight = 600_000L;
                foodPerPersonDay = 250_000L;
                actPerPersonDay = 160_000L;
            }
            default -> {
                roomPerNight = 450_000L;
                foodPerPersonDay = 200_000L;
                actPerPersonDay = 120_000L;
            }
        }

        long lodging = (long) nights * rooms * roomPerNight;
        long food = (long) safeDays * safePeople * foodPerPersonDay;
        long activities = (long) safeDays * safePeople * actPerPersonDay;
        long total = lodging + food + activities;
        long perPerson = Math.round((double) total / safePeople);
        return new TripCostEstimate(lodging, food, activities, total, perPerson, rooms, nights);
    }

    static PlaceDetail placeDetails(String title, String category, String area, String description) {
        String safeArea = (area == null || area.isEmpty()) ? "địa phương" : area;
        PlaceHint hint = describePlace(title, category, safeArea);
        String f = " " + TravelCatalog.fold(title == null ? "" : title).replaceAll("[^a-z0-9]+", " ") + " ";
        String cat = category == null ? "" : category;
        String summary = (description != null && !description.trim().isEmpty())
                ? description.trim()
                : title + " thuộc nhóm " + hint.subtitle().toLowerCase(java.util.Locale.forLanguageTag("vi-VN"))
                + " tại " + safeArea + (hint.priceRange().isEmpty() ? "." : " (mức giá tham khảo " + hint.priceRange() + ").");

        if (cat.contains("Chỗ ở")) {
            StayEstimate stay = forArea(safeArea).stay();
            List<MenuItem> rooms;
            if (containsAny(f, " resort ", " villa ", " biet thu ")) {
                rooms = List.of(
                        new MenuItem("Phòng Deluxe / hướng vườn", "~1,5tr – 2,8tr ₫/đêm"),
                        new MenuItem("Phòng hướng biển / Villa gia đình", "~2,8tr – 4,5tr ₫/đêm"),
                        new MenuItem("Tiện ích phổ biến", "Ăn sáng · Hồ bơi")
                );
            } else if (containsAny(f, " homestay ", " hostel ", " dorm ", " guesthouse ", " motel ", " nha nghi ", " house ")) {
                rooms = List.of(
                        new MenuItem("Phòng đôi tiêu chuẩn (2 khách)", compactPrice(stay.budgetRange())),
                        new MenuItem("Phòng gia đình / nhóm (4 khách)", "~500k – 1tr ₫/đêm"),
                        new MenuItem("Tiện ích phổ biến", "Gửi hành lý · Thuê xe máy")
                );
            } else {
                rooms = List.of(
                        new MenuItem("Phòng tiêu chuẩn (2 khách)", compactPrice(stay.hotelRange())),
                        new MenuItem("Phòng cao cấp / gia đình", "~1,2tr – 2,8tr ₫/đêm"),
                        new MenuItem("Gợi ý khu vực", "Nên tra giá theo ngày ở")
                );
            }
            return new PlaceDetail(summary, "Nhận phòng thường từ 14:00 · Trả phòng 12:00",
                    "Hạng phòng & giá tham khảo", rooms);
        }

        if (cat.contains("Cà phê")) {
            List<MenuItem> drinks = containsAny(f, " tra sua ", " tea ", " matcha ")
                    ? List.of(
                    new MenuItem("Trà sữa trân châu / ô long", "~30k – 50k ₫"),
                    new MenuItem("Trà trái cây tươi", "~35k – 55k ₫"),
                    new MenuItem("Topping & bánh ăn kèm", "~10k – 35k ₫"))
                    : List.of(
                    new MenuItem("Cà phê sữa đá / Bạc xỉu", "~25k – 45k ₫"),
                    new MenuItem("Cà phê muối / Cà phê trứng", "~35k – 55k ₫"),
                    new MenuItem("Trà trái cây / Nước ép", "~35k – 60k ₫"),
                    new MenuItem("Bánh ngọt ăn kèm", "~30k – 55k ₫"));
            return new PlaceDetail(summary, "Giờ mở cửa thường lệ: ~07:00 – 22:00",
                    "Đồ uống gợi ý (giá tham khảo)", drinks);
        }

        if (cat.contains("Ăn uống")) {
            if (containsAny(f, " pho ")) {
                return new PlaceDetail(summary, "Giờ phục vụ thường lệ: ~06:00 – 21:00",
                        "Món tiêu biểu (giá tham khảo)", List.of(
                        new MenuItem("Phở bò tái chín / tái nạm", "~50k – 65k ₫"),
                        new MenuItem("Phở đặc biệt đầy đủ", "~65k – 75k ₫"),
                        new MenuItem("Quẩy nóng & trứng chần", "~10k – 15k ₫")));
            }
            if (containsAny(f, " bun ca ", " bun sua ")) {
                return new PlaceDetail(summary, "Giờ phục vụ thường lệ: ~06:30 – 21:00",
                        "Món tiêu biểu (giá tham khảo)", List.of(
                        new MenuItem("Bún chả cá đặc biệt", "~40k – 55k ₫"),
                        new MenuItem("Bún sứa chả cá", "~45k – 55k ₫"),
                        new MenuItem("Bún cá dầm / thập cẩm", "~45k – 60k ₫"),
                        new MenuItem("Chả cá ăn thêm / trà đá", "~10k – 25k ₫")));
            }
            if (containsAny(f, " bun bo ")) {
                return new PlaceDetail(summary, "Giờ phục vụ thường lệ: ~06:30 – 21:00",
                        "Món tiêu biểu (giá tham khảo)", List.of(
                        new MenuItem("Bún bò giò chả cua", "~40k – 55k ₫"),
                        new MenuItem("Bún bò tái nạm gân", "~45k – 60k ₫"),
                        new MenuItem("Chả Huế / thịt thêm", "~15k – 25k ₫")));
            }
            if (containsAny(f, " bun cha ")) {
                return new PlaceDetail(summary, "Giờ phục vụ thường lệ: ~10:00 – 20:30",
                        "Món tiêu biểu (giá tham khảo)", List.of(
                        new MenuItem("Suất bún chả nướng đầy đủ", "~45k – 65k ₫"),
                        new MenuItem("Nem cua bể chiên giòn", "~25k – 35k ₫"),
                        new MenuItem("Nước sấu / trà đá", "~10k – 20k ₫")));
            }
            if (containsAny(f, " bun ")) {
                return new PlaceDetail(summary, "Giờ phục vụ thường lệ: ~06:30 – 21:00",
                        "Món tiêu biểu (giá tham khảo)", List.of(
                        new MenuItem("Tô bún tiêu chuẩn", "~35k – 50k ₫"),
                        new MenuItem("Tô bún đặc biệt đầy đủ", "~50k – 65k ₫"),
                        new MenuItem("Đồ ăn thêm & đồ uống", "~10k – 25k ₫")));
            }
            if (containsAny(f, " hu tieu ", " mi quang ", " cao lau ", " banh canh ", " mien ", " mi ")) {
                return new PlaceDetail(summary, "Giờ phục vụ thường lệ: ~06:30 – 21:30",
                        "Món tiêu biểu (giá tham khảo)", List.of(
                        new MenuItem("Tô nước / tô khô tiêu chuẩn", "~40k – 55k ₫"),
                        new MenuItem("Tô đặc biệt hải sản / thịt", "~55k – 70k ₫"),
                        new MenuItem("Quẩy / bánh tráng / trà tắc", "~10k – 20k ₫")));
            }
            if (containsAny(f, " banh mi ")) {
                return new PlaceDetail(summary, "Giờ phục vụ thường lệ: ~06:00 – 21:30",
                        "Món tiêu biểu (giá tham khảo)", List.of(
                        new MenuItem("Bánh mì thập cẩm đặc biệt", "~25k – 45k ₫"),
                        new MenuItem("Bánh mì pate / thịt nướng", "~20k – 35k ₫"),
                        new MenuItem("Sữa đậu nành / cà phê sữa", "~15k – 25k ₫")));
            }
            if (containsAny(f, " nem nuong ", " nem lui ", " nem ")) {
                return new PlaceDetail(summary, "Giờ phục vụ thường lệ: ~10:00 – 21:30",
                        "Món tiêu biểu (giá tham khảo)", List.of(
                        new MenuItem("Phần nem nướng cuốn đầy đủ", "~55k – 75k ₫"),
                        new MenuItem("Nem nướng / ram giòn gọi thêm", "~30k – 50k ₫"),
                        new MenuItem("Nước sâm / trà đá", "~10k – 20k ₫")));
            }
            if (containsAny(f, " banh can ", " banh xeo ", " banh khot ", " banh cuon ", " banh beo ", " banh hoi ", " banh uot ", " banh da ")) {
                return new PlaceDetail(summary, "Giờ phục vụ thường lệ: ~07:00 – 21:00",
                        "Món tiêu biểu (giá tham khảo)", List.of(
                        new MenuItem("Đĩa bánh nhân tôm / mực / thịt", "~40k – 65k ₫"),
                        new MenuItem("Đĩa thập cẩm đặc biệt", "~55k – 75k ₫"),
                        new MenuItem("Chả / xíu mại ăn kèm & đồ uống", "~15k – 25k ₫")));
            }
            if (containsAny(f, " com ")) {
                return new PlaceDetail(summary, "Giờ phục vụ thường lệ: ~10:00 – 21:00",
                        "Món tiêu biểu (giá tham khảo)", List.of(
                        new MenuItem("Cơm phần món chính đặc trưng", "~45k – 65k ₫"),
                        new MenuItem("Cơm phần đặc biệt đầy đủ", "~65k – 90k ₫"),
                        new MenuItem("Canh / đồ ăn thêm & trà đá", "~10k – 25k ₫")));
            }
            if (containsAny(f, " lau ", " hotpot ")) {
                return new PlaceDetail(summary, "Giờ phục vụ thường lệ: ~11:00 – 22:30",
                        "Món tiêu biểu (giá tham khảo)", List.of(
                        new MenuItem("Nồi lẩu nhỏ (2–3 người)", "~180k – 260k ₫"),
                        new MenuItem("Nồi lẩu lớn (4–5 người)", "~280k – 380k ₫"),
                        new MenuItem("Đồ nhúng & rau gọi thêm", "~40k – 85k ₫")));
            }
            if (containsAny(f, " hai san ", " seafood ", " oc ", " cua ", " ghe ", " tom ", " muc ", " ca ")) {
                return new PlaceDetail(summary, "Giờ phục vụ thường lệ: ~11:00 – 23:00",
                        "Món tiêu biểu (giá tham khảo)", List.of(
                        new MenuItem("Ốc hương / sò huyết nướng", "~80k – 150k ₫"),
                        new MenuItem("Mực hấp gừng / nướng sa tế", "~120k – 220k ₫"),
                        new MenuItem("Lẩu hải sản / cơm chiên hải sản", "~150k – 320k ₫"),
                        new MenuItem("Tôm hùm / ghẹ tươi sống", "Theo thời giá/kg")));
            }
            if (containsAny(f, " nuong ", " bbq ", " bo ", " vit ", " ga ", " de ", " cuu ")) {
                return new PlaceDetail(summary, "Giờ phục vụ thường lệ: ~10:30 – 22:30",
                        "Món tiêu biểu (giá tham khảo)", List.of(
                        new MenuItem("Món nướng đặc trưng của quán", "~110k – 200k ₫"),
                        new MenuItem("Combo nướng nhóm 2–3 người", "~220k – 360k ₫"),
                        new MenuItem("Gỏi / rau cuốn & đồ uống", "~35k – 75k ₫")));
            }
            if (containsAny(f, " chay ", " vegan ", " vegetarian ")) {
                return new PlaceDetail(summary, "Giờ phục vụ thường lệ: ~07:00 – 21:00",
                        "Món tiêu biểu (giá tham khảo)", List.of(
                        new MenuItem("Cơm chay thập cẩm", "~35k – 55k ₫"),
                        new MenuItem("Bún / phở chay nấm", "~35k – 50k ₫"),
                        new MenuItem("Lẩu nấm chay (2–3 người)", "~150k – 240k ₫")));
            }
            if (containsAny(f, " sushi ", " ramen ", " izakaya ", " sakura ", " hanami ", " sashimi ", " korean ", " han quoc ", " thai ", " tuk tuk ")) {
                return new PlaceDetail(summary, "Giờ phục vụ thường lệ: ~11:00 – 22:00",
                        "Món tiêu biểu (giá tham khảo)", List.of(
                        new MenuItem("Set sushi / món chính đặc trưng", "~120k – 260k ₫"),
                        new MenuItem("Mì ramen / pad thái / cơm trộn", "~80k – 145k ₫"),
                        new MenuItem("Khai vị & trà xanh / đồ uống", "~30k – 65k ₫")));
            }
            if (containsAny(f, " pizza ", " burger ", " steak ", " bistro ", " pasta ", " pub ", " beer ", " bar ", " lounge ", " grill ")) {
                return new PlaceDetail(summary, "Giờ phục vụ thường lệ: ~10:30 – 23:00",
                        "Món tiêu biểu (giá tham khảo)", List.of(
                        new MenuItem("Burger / Pizza cỡ vừa", "~110k – 220k ₫"),
                        new MenuItem("Pasta / Beefsteak", "~130k – 260k ₫"),
                        new MenuItem("Khoai tây chiên & đồ uống", "~45k – 85k ₫")));
            }
            if (containsAny(f, " che ", " kem ", " fruit ", " sinh to ", " an vat ")) {
                return new PlaceDetail(summary, "Giờ phục vụ thường lệ: ~13:00 – 22:30",
                        "Món tiêu biểu (giá tham khảo)", List.of(
                        new MenuItem("Chè / kem / trái cây tô", "~20k – 45k ₫"),
                        new MenuItem("Sinh tố / nước ép tươi", "~25k – 45k ₫"),
                        new MenuItem("Đồ ăn vặt ăn kèm", "~15k – 35k ₫")));
            }
            // Fallback for local restaurants: surface area specialties & typical price ranges
            java.util.ArrayList<MenuItem> fallback = new java.util.ArrayList<>();
            List<Specialty> localSpecs = forArea(safeArea).specialties();
            for (int i = 0; i < Math.min(3, localSpecs.size()); i++) {
                fallback.add(new MenuItem(localSpecs.get(i).name(), compactPrice(localSpecs.get(i).price())));
            }
            fallback.add(new MenuItem("Đồ uống / món gọi thêm", "~15k – 35k ₫"));
            return new PlaceDetail(summary, "Giờ phục vụ thường lệ: ~08:00 – 22:00",
                    "Gợi ý món & giá tham khảo khu vực", fallback);
        }

        // Sightseeing / nature / beach / history / shopping
        return new PlaceDetail(summary,
                cat.contains("Biển") ? "Đẹp nhất vào sáng sớm hoặc chiều mát (06:00 – 17:30)"
                        : cat.contains("Mua sắm") ? "Thường mở cửa: ~07:00 – 21:30"
                        : "Nên kiểm tra giờ mở cửa & giá vé trước khi ghé",
                "", List.of());
    }

    static PlaceHint describePlace(String title, String category, String area) {
        String f = " " + TravelCatalog.fold(title == null ? "" : title).replaceAll("[^a-z0-9]+", " ") + " ";
        String cat = category == null ? "" : category;

        if (cat.contains("Chỗ ở")) {
            StayEstimate stay = forArea(area).stay();
            if (containsAny(f, " resort ")) return new PlaceHint("Resort nghỉ dưỡng", "~1,5tr – 4,5tr ₫/đêm");
            if (containsAny(f, " villa ", " biet thu ")) return new PlaceHint("Villa nghỉ dưỡng", "~1,2tr – 3,5tr ₫/đêm");
            if (containsAny(f, " homestay ", " hostel ", " dorm ", " guesthouse ", " guest house ", " motel ", " nha nghi ", " house ")) {
                return new PlaceHint("Homestay / Nhà nghỉ", compactPrice(stay.budgetRange()));
            }
            if (containsAny(f, " hotel ", " khach san ", " suite ", " boutique ")) {
                return new PlaceHint("Khách sạn", compactPrice(stay.hotelRange()));
            }
            return new PlaceHint("Cơ sở lưu trú", compactPrice(stay.budgetRange()));
        }

        if (cat.contains("Ăn uống")) {
            if (containsAny(f, " pho ")) return new PlaceHint("Phở truyền thống", "~45k – 75k ₫");
            if (containsAny(f, " bun ca ", " bun sua ")) return new PlaceHint("Bún cá / bún sứa", "~35k – 55k ₫");
            if (containsAny(f, " bun bo ")) return new PlaceHint("Bún bò", "~35k – 60k ₫");
            if (containsAny(f, " bun cha ")) return new PlaceHint("Bún chả", "~45k – 75k ₫");
            if (containsAny(f, " bun ")) return new PlaceHint("Bún đặc sản", "~35k – 65k ₫");
            if (containsAny(f, " hu tieu ", " mi quang ", " cao lau ", " banh canh ", " mien ", " mi ")) {
                return new PlaceHint("Hủ tiếu / Mì địa phương", "~35k – 65k ₫");
            }
            if (containsAny(f, " banh mi ")) return new PlaceHint("Bánh mì", "~20k – 45k ₫");
            if (containsAny(f, " banh can ", " banh xeo ", " banh khot ", " banh cuon ", " banh beo ", " banh hoi ", " banh uot ", " banh da ")) {
                return new PlaceHint("Bánh đặc sản địa phương", "~30k – 70k ₫");
            }
            if (containsAny(f, " nem nuong ", " nem lui ", " nem ")) return new PlaceHint("Nem nướng đặc sản", "~50k – 85k ₫");
            if (containsAny(f, " com ")) return new PlaceHint("Quán cơm địa phương", "~40k – 85k ₫");
            if (containsAny(f, " chao ")) return new PlaceHint("Cháo nóng", "~25k – 55k ₫");
            if (containsAny(f, " buffet ")) return new PlaceHint("Nhà hàng Buffet", "~180k – 350k ₫");
            if (containsAny(f, " lau ", " hotpot ")) return new PlaceHint("Quán lẩu", "~180k – 350k ₫/nồi");
            if (containsAny(f, " hai san ", " seafood ", " oc ", " cua ", " ghe ", " tom ", " muc ", " ca ")) {
                return new PlaceHint("Hải sản & món biển", "~150k – 350k ₫");
            }
            if (containsAny(f, " nuong ", " bbq ", " bo ", " vit ", " ga ", " de ", " cuu ")) {
                return new PlaceHint("Quán nướng / đặc sản", "~80k – 220k ₫");
            }
            if (containsAny(f, " chay ", " vegan ", " vegetarian ")) return new PlaceHint("Quán chay", "~35k – 80k ₫");
            if (containsAny(f, " sushi ", " ramen ", " izakaya ", " sakura ", " hanami ", " sashimi ", " korean ", " han quoc ", " thai ", " tuk tuk ")) {
                return new PlaceHint("Ẩm thực Á / Nhật – Hàn – Thái", "~120k – 280k ₫");
            }
            if (containsAny(f, " pizza ", " burger ", " steak ", " bistro ", " pasta ", " pub ", " beer ", " bar ", " lounge ", " grill ")) {
                return new PlaceHint("Món Âu / Bistro", "~100k – 250k ₫");
            }
            if (containsAny(f, " che ", " kem ", " tra sua ", " fruit ", " sinh to ", " an vat ")) {
                return new PlaceHint("Ăn vặt & tráng miệng", "~20k – 50k ₫");
            }
            if (containsAny(f, " cho ", " market ")) return new PlaceHint("Chợ ẩm thực địa phương", "~25k – 80k ₫");
            return new PlaceHint("Quán ăn địa phương", "~40k – 150k ₫");
        }

        if (cat.contains("Cà phê")) {
            if (containsAny(f, " tra sua ", " tea ", " matcha ")) return new PlaceHint("Trà & trà sữa", "~25k – 55k ₫");
            if (containsAny(f, " katinat ", " highlands ", " phuc long ", " starbucks ", " roastery ")) {
                return new PlaceHint("Cà phê thương hiệu", "~40k – 75k ₫");
            }
            return new PlaceHint("Quán cà phê & đồ uống", "~25k – 60k ₫");
        }

        if (cat.contains("Biển")) return new PlaceHint("Bãi biển & đảo", "");
        if (cat.contains("Thiên nhiên")) return new PlaceHint("Cảnh quan thiên nhiên", "");
        if (cat.contains("Lịch sử")) return new PlaceHint("Di tích lịch sử – văn hóa", "");
        if (cat.contains("Mua sắm")) return new PlaceHint("Chợ & mua sắm", "");
        if (cat.contains("Giải trí")) return new PlaceHint("Vui chơi & giải trí", "");
        if (cat.contains("Tham quan")) return new PlaceHint("Điểm tham quan nổi bật", "");
        return new PlaceHint(cat.isEmpty() ? "Địa điểm gợi ý" : cat.replace("|", " · "), "");
    }

    static String compactPrice(String range) {
        if (range == null || range.isEmpty()) return "";
        String shortened = range
                .replace(".000.000", "tr")
                .replace(".500.000", ",5tr")
                .replace(".800.000", ",8tr")
                .replace(".400.000", ",4tr")
                .replace(".300.000", ",3tr")
                .replace(".200.000", ",2tr")
                .replace(".700.000", ",7tr")
                .replace(".600.000", ",6tr")
                .replace(".000", "k");
        return shortened.startsWith("~") ? shortened : "~" + shortened;
    }

    private static boolean containsAny(String haystack, String... needles) {
        for (String needle : needles) {
            if (haystack.contains(needle)) return true;
        }
        return false;
    }

    static AreaGuide forArea(String area) {
        String key = PlaceFeed.areaKey(area == null ? "" : area);
        return switch (key) {
            case "ha noi" -> guide(
                    stay("300.000 – 650.000 ₫/đêm", "900.000 – 2.500.000 ₫/đêm",
                            "Phố cổ & quanh Hồ Hoàn Kiếm tiện đi bộ ăn uống; Hồ Tây thoáng và yên tĩnh hơn."),
                    spec("Phở bò Hà Nội", "45.000 – 75.000 ₫", "Nước dùng thanh, ăn sáng ngon quanh phố cổ và Bát Đàn."),
                    spec("Bún chả", "45.000 – 70.000 ₫", "Chả nướng than hoa ăn kèm bún và nem cua bể."),
                    spec("Chả cá Lã Vọng", "140.000 – 220.000 ₫", "Cá lăng nướng nghệ ăn với thì là, hành hoa và mắm tôm."),
                    spec("Cà phê trứng", "35.000 – 55.000 ₫", "Thức uống đặc trưng tại Cà phê Giảng hoặc phố cổ."),
                    spec("Bún thang / Xôi xéo", "30.000 – 60.000 ₫", "Món ăn sáng truyền thống nhẹ bụng.")
            );
            case "tp. ho chi minh" -> guide(
                    stay("350.000 – 750.000 ₫/đêm", "1.000.000 – 2.800.000 ₫/đêm",
                            "Quận 1 & Quận 3 tiện tham quan di tích, cà phê và chợ Bến Thành."),
                    spec("Cơm tấm sườn bì chả", "45.000 – 85.000 ₫", "Món đặc trưng Sài Gòn, có từ sáng đến đêm khuya."),
                    spec("Hủ tiếu Nam Vang", "50.000 – 80.000 ₫", "Chọn hủ tiếu khô hoặc nước, thêm tôm thịt và tóp mỡ."),
                    spec("Bánh mì Sài Gòn", "25.000 – 65.000 ₫", "Vỏ giòn rụm, nhân pate, chả lụa, thịt nguội đầy đặn."),
                    spec("Ốc & hải sản đường phố", "60.000 – 150.000 ₫/đĩa", "Sôi động nhất vào buổi tối khu Quận 4, Quận 1."),
                    spec("Cà phê sữa đá", "25.000 – 55.000 ₫", "Đậm vị rang xay, thưởng thức kiểu cà phê bệt hoặc quán cổ.")
            );
            case "da nang" -> guide(
                    stay("300.000 – 650.000 ₫/đêm", "800.000 – 2.200.000 ₫/đêm",
                            "Gần biển Mỹ Khê tiện tắm biển; ven sông Hàn tiện dạo Cầu Rồng và ăn uống."),
                    spec("Mì Quảng", "35.000 – 55.000 ₫", "Tôm thịt, gà hoặc ếch ăn cùng bánh tráng nướng và rau sống."),
                    spec("Bánh tráng cuốn thịt heo", "70.000 – 120.000 ₫", "Thịt heo hai đầu da chấm mắm nêm đậm đà."),
                    spec("Bún chả cá Đà Nẵng", "35.000 – 55.000 ₫", "Nước dùng ngọt thanh từ xương cá, ăn sáng rất hợp."),
                    spec("Bánh xèo nem lụi", "50.000 – 90.000 ₫", "Vỏ giòn rụm chấm nước lèo đậu phộng béo thơm."),
                    spec("Hải sản ven biển", "150.000 – 350.000 ₫/người", "Nên hỏi giá theo cân trước khi gọi dọc đường Võ Nguyên Giáp.")
            );
            case "hoi an", "quang nam" -> guide(
                    stay("300.000 – 700.000 ₫/đêm", "850.000 – 2.200.000 ₫/đêm",
                            "Gần phố cổ dễ dạo đèn lồng buổi tối; khu biển An Bàng hợp nghỉ dưỡng yên tĩnh."),
                    spec("Cao lầu Hội An", "40.000 – 60.000 ₫", "Sợi mì vàng dai ăn kèm thịt xá xíu, da heo giòn và rau Trà Quế."),
                    spec("Cơm gà Hội An", "40.000 – 65.000 ₫", "Cơm nấu nước luộc gà vàng óng ăn cùng gà xé trộn rau răm."),
                    spec("Bánh mì Hội An", "25.000 – 45.000 ₫", "Bánh mì giòn với nước sốt đậm vị đặc trưng phố cổ."),
                    spec("Bánh bao – bánh vạc", "50.000 – 80.000 ₫", "Bánh hoa hồng trắng nhân tôm thịt hấp trong suốt."),
                    spec("Nước Mót thảo mộc", "15.000 – 25.000 ₫", "Thức uống giải nhiệt thơm chanh sả và lá sen.")
            );
            case "hue" -> guide(
                    stay("250.000 – 550.000 ₫/đêm", "700.000 – 1.800.000 ₫/đêm",
                            "Khu phố Tây hoặc gần sông Hương thuận tiện sang Đại Nội và đi ăn đêm."),
                    spec("Bún bò Huế", "35.000 – 55.000 ₫", "Đậm vị sả ruốc, giò heo và chả cua Huế."),
                    spec("Cơm hến / Bún hến", "15.000 – 30.000 ₫", "Hến xào, tóp mỡ, đậu phộng và nước hến nóng cay nhẹ."),
                    spec("Bánh bèo – nậm – lọc", "30.000 – 55.000 ₫/mẹt", "Nên gọi khay thập cẩm để thử đủ các loại bánh Huế."),
                    spec("Nem lụi & bánh khoái", "50.000 – 90.000 ₫", "Chấm nước lèo gan đậu phộng đặc sánh."),
                    spec("Chè hẻm Huế & cà phê muối", "15.000 – 35.000 ₫", "Chè bột lọc heo quay và cà phê muối bản địa.")
            );
            case "da lat", "lam dong" -> guide(
                    stay("280.000 – 650.000 ₫/đêm", "750.000 – 2.000.000 ₫/đêm",
                            "Gần Hồ Xuân Hương / chợ Đà Lạt tiện đi bộ; khu đồi thông xa trung tâm hợp ngắm view."),
                    spec("Lẩu gà lá é", "220.000 – 350.000 ₫/nồi", "Nồi nhỏ đủ 2–3 người, ăn nóng rất hợp tiết trời se lạnh."),
                    spec("Bánh căn Đà Lạt", "35.000 – 60.000 ₫", "Bánh nướng khuôn đất chấm nước mắm xíu mại béo thơm."),
                    spec("Bánh mì xíu mại", "25.000 – 45.000 ₫", "Món ăn sáng ấm bụng đặc trưng phố núi."),
                    spec("Bánh ướt lòng gà", "40.000 – 65.000 ₫", "Bánh ướt mềm kết hợp thịt gà ta xé và lòng mề."),
                    spec("Sữa đậu nành & bánh tráng nướng", "15.000 – 35.000 ₫", "Món ăn vặt không thể thiếu ở chợ đêm Đà Lạt.")
            );
            case "nha trang", "khanh hoa" -> guide(
                    stay("280.000 – 650.000 ₫/đêm", "800.000 – 2.400.000 ₫/đêm",
                            "Dọc đường Trần Phú tiện ra biển và đi tour đảo; khu trung tâm nhiều quán ăn ngon."),
                    spec("Bún chả cá & bún sứa", "35.000 – 55.000 ₫", "Chả cá thu dai ngọt, sứa giòn với nước dùng thanh."),
                    spec("Nem nướng Ninh Hòa", "55.000 – 85.000 ₫", "Cuốn bánh tráng, ram giòn và chấm sốt nếp đặc sánh."),
                    spec("Bánh căn hải sản", "40.000 – 75.000 ₫", "Nhân mực, tôm tươi đổ nóng ăn kèm xoài bào."),
                    spec("Hải sản Tháp Bà / Bờ Kè", "150.000 – 350.000 ₫/người", "Tôm hùm, ốc hương, sò huyết tươi sống.")
            );
            case "phu quoc", "kien giang" -> guide(
                    stay("350.000 – 800.000 ₫/đêm", "1.000.000 – 3.500.000 ₫/đêm",
                            "Dương Đông tiện ăn uống, chợ đêm; An Thới gần cáp treo Hòn Thơm và Bãi Kem."),
                    spec("Bún quậy Kiến Xây", "50.000 – 85.000 ₫", "Chả tôm cá tươi quậy trực tiếp vào tô, tự pha nước chấm tắc ớt."),
                    spec("Gỏi cá trích", "120.000 – 180.000 ₫/đĩa", "Cá trích tươi cuốn bánh tráng, dừa nạo và rau rừng."),
                    spec("Bún kèn Phú Quốc", "35.000 – 55.000 ₫", "Nước dùng cá xay nấu nước cốt dừa béo thơm."),
                    spec("Ghẹ Hàm Ninh & nhum nướng", "180.000 – 400.000 ₫/người", "Nên hỏi giá theo kg trước khi chọn hải sản.")
            );
            case "ninh binh" -> guide(
                    stay("280.000 – 700.000 ₫/đêm", "750.000 – 1.800.000 ₫/đêm",
                            "Khu Tam Cốc nhiều homestay đẹp và quán ăn buổi tối; khu Tràng An gần bến thuyền."),
                    spec("Thịt dê núi Ninh Bình", "150.000 – 280.000 ₫/món", "Dê tái chanh, dê nướng tảng, lẩu dê ăn kèm sung muối."),
                    spec("Cơm cháy sốt dê", "60.000 – 120.000 ₫", "Cơm cháy giòn rụm chấm nước sốt dê nóng hổi."),
                    spec("Miến lươn & bún mọc Kim Sơn", "35.000 – 55.000 ₫", "Bữa sáng đậm vị địa phương."),
                    spec("Ốc núi hấp gừng", "90.000 – 140.000 ₫", "Thường ngon nhất từ tháng 4 đến tháng 8.")
            );
            case "sa pa", "lao cai" -> guide(
                    stay("280.000 – 700.000 ₫/đêm", "800.000 – 2.200.000 ₫/đêm",
                            "Trung tâm gần Nhà thờ đá tiện đi ăn; bản Tả Van / Lao Chải yên bình ngắm ruộng bậc thang."),
                    spec("Lẩu cá hồi / cá tầm Sa Pa", "350.000 – 600.000 ₫/nồi", "Nồi cho 2–4 người, cá tươi chắc thịt ăn cùng rau cải mèo."),
                    spec("Thắng cố & lợn cắp nách", "150.000 – 260.000 ₫/món", "Hương vị vùng cao ăn cùng mèn mén và rượu táo mèo."),
                    spec("Đồ nướng Sa Pa", "15.000 – 40.000 ₫/xiên", "Cơm lam, thịt xiên cải mèo, trứng nướng rất hợp buổi tối."),
                    spec("Phở chua / Xôi bảy màu", "35.000 – 55.000 ₫", "Đặc sản vùng núi Lào Cai.")
            );
            case "ha giang" -> guide(
                    stay("200.000 – 500.000 ₫/đêm", "550.000 – 1.300.000 ₫/đêm",
                            "Chọn homestay tại Yên Minh, Đồng Văn hoặc Mèo Vạc theo từng chặng vòng cung."),
                    spec("Cháo ấu tẩu", "40.000 – 60.000 ₫", "Món ăn đêm đặc trưng Hà Giang, vị bùi hơi đắng hậu ngọt."),
                    spec("Bánh cuốn trứng Đồng Văn", "30.000 – 45.000 ₫", "Bánh cuốn tráng nóng ăn ngập trong bát nước xương hầm."),
                    spec("Lẩu gà đen", "280.000 – 450.000 ₫/nồi", "Gà bản chắc thịt hầm rau rừng ấm bụng trên cao nguyên đá."),
                    spec("Thắng dền & bánh tam giác mạch", "15.000 – 30.000 ₫", "Ăn vặt buổi tối tại phố cổ Đồng Văn.")
            );
            case "cao bang" -> guide(
                    stay("200.000 – 450.000 ₫/đêm", "550.000 – 1.200.000 ₫/đêm",
                            "Nghỉ tại TP. Cao Bằng hoặc làng đá Khuổi Ky gần thác Bản Giốc."),
                    spec("Phở vịt quay Cao Bằng", "40.000 – 60.000 ₫", "Vịt quay mắc mật thơm lừng ăn kèm măng ớt ngâm."),
                    spec("Bánh cuốn canh xương", "30.000 – 45.000 ₫", "Bánh cuốn trứng nóng ăn cùng nước canh xương và giò."),
                    spec("Phở chua Cao Bằng", "40.000 – 55.000 ₫", "Trộn thịt ba chỉ, khoai môn chiên giòn và lạc rang."),
                    spec("Hạt dẻ Trùng Khánh", "60.000 – 100.000 ₫/kg", "Quà đặc sản bùi thơm nổi tiếng vùng biên.")
            );
            case "quang ninh" -> guide(
                    stay("300.000 – 700.000 ₫/đêm", "850.000 – 2.500.000 ₫/đêm",
                            "Khu Bãi Cháy gần cảng tàu thăm vịnh; khu Hòn Gai gần chợ hải sản và nhiều quán địa phương."),
                    spec("Bánh cuốn chả mực Hạ Long", "45.000 – 75.000 ₫", "Chả mực giã tay giòn sần sật ăn kèm bánh cuốn nóng."),
                    spec("Bún bề bề / Bún hải sản", "45.000 – 70.000 ₫", "Nhiều bề bề, tôm, chả mực, nước dùng chua thanh."),
                    spec("Sam biển & sá sùng", "150.000 – 350.000 ₫/món", "Đặc sản biển hiếm nổi tiếng Quảng Ninh."),
                    spec("Sữa chua trân châu Hạ Long", "25.000 – 40.000 ₫", "Món tráng miệng giải nhiệt rất được ưa chuộng.")
            );
            case "hai phong" -> guide(
                    stay("250.000 – 550.000 ₫/đêm", "700.000 – 1.800.000 ₫/đêm",
                            "Trung tâm quận Hồng Bàng / Ngô Quyền tiện foodtour; đảo Cát Bà hợp nghỉ biển."),
                    spec("Bánh đa cua Hải Phòng", "35.000 – 55.000 ₫", "Bánh đa đỏ dai, gạch cua thơm, chả lá lốt và tôm."),
                    spec("Bánh mì que cay", "3.000 – 5.000 ₫/chiếc", "Nhân pate béo nướng giòn chấm chí chương cay."),
                    spec("Nem cua bể", "60.000 – 95.000 ₫", "Nem vuông đầy thịt cua bể ăn kèm bún chả."),
                    spec("Dừa dầm & cà phê cốt dừa", "25.000 – 40.000 ₫", "Món ăn vặt nổi tiếng khắp khu chợ Cố Đạo.")
            );
            case "ba ria - vung tau" -> guide(
                    stay("300.000 – 700.000 ₫/đêm", "850.000 – 2.300.000 ₫/đêm",
                            "Khu Bãi Sau (Thùy Vân) tiện tắm biển; Bãi Trước gần nhiều quán cà phê và nhà hàng."),
                    spec("Bánh khọt Vũng Tàu", "50.000 – 85.000 ₫/đĩa", "Vỏ giòn rụm, tôm tươi, cuốn rau sống chấm mắm chua ngọt."),
                    spec("Lẩu cá đuối", "180.000 – 300.000 ₫/nồi", "Lẩu măng chua đậm đà, đủ 2–4 người ăn."),
                    spec("Bánh bông lan trứng muối", "40.000 – 75.000 ₫/hộp", "Đặc sản mua làm quà gần khu Bãi Trước."),
                    spec("Hải sản chợ Xóm Lưới", "150.000 – 320.000 ₫/người", "Mua hải sản tươi nhờ chế biến tại chỗ.")
            );
            case "can tho" -> guide(
                    stay("250.000 – 550.000 ₫/đêm", "700.000 – 1.700.000 ₫/đêm",
                            "Gần bến Ninh Kiều thuận tiện đi thuyền chợ nổi Cái Răng sáng sớm và dạo chợ đêm."),
                    spec("Bún riêu / Hủ tiếu trên chợ nổi", "30.000 – 45.000 ₫", "Trải nghiệm ăn sáng lắc lư ngay trên ghe ở Cái Răng."),
                    spec("Lẩu vịt nấu chao", "180.000 – 300.000 ₫/nồi", "Thịt vịt mềm béo vị chao, ăn cùng khoai môn và rau muống."),
                    spec("Bánh xèo củ hủ dừa", "55.000 – 95.000 ₫", "Vỏ mỏng giòn, nhân tôm thịt và củ hủ dừa ngọt thanh."),
                    spec("Nem nướng Cái Răng & bánh cống", "35.000 – 65.000 ₫", "Món ăn vặt đặc trưng đất Tây Đô.")
            );
            case "quy nhon", "binh dinh" -> guide(
                    stay("280.000 – 650.000 ₫/đêm", "750.000 – 2.000.000 ₫/đêm",
                            "Dọc đường Xuân Diệu / Nguyễn Huệ sát biển và gần phố ẩm thực Quy Nhơn."),
                    spec("Bánh xèo tôm nhảy", "30.000 – 55.000 ₫", "Tôm đất tươi ngọt đổ trên vỏ bánh giòn tan."),
                    spec("Bánh hỏi cháo lòng", "35.000 – 55.000 ₫", "Bữa sáng chuẩn vị Bình Định."),
                    spec("Bún cá Quy Nhơn", "35.000 – 50.000 ₫", "Chả cá thu dai thơm, nước dùng thanh không tanh."),
                    spec("Hải sản Nhơn Lý / Eo Gió", "150.000 – 300.000 ₫/người", "Cầu gai, ốc vú nàng, tôm hùm tươi.")
            );
            case "phu yen" -> guide(
                    stay("250.000 – 550.000 ₫/đêm", "650.000 – 1.600.000 ₫/đêm",
                            "Trung tâm TP. Tuy Hòa gần Tháp Nghinh Phong và tiện đi Gành Đá Đĩa, Bãi Xép."),
                    spec("Mắt cá ngừ đại dương", "50.000 – 85.000 ₫/thố", "Hầm thuốc bắc nóng hổi, món nổi tiếng nhất xứ Nẫu."),
                    spec("Bánh canh hẹ", "25.000 – 40.000 ₫", "Phủ xanh lá hẹ thơm cùng chả cá chiên."),
                    spec("Cơm gà Tuy Hòa", "35.000 – 55.000 ₫", "Cơm nấu nước gà ăn kèm đồ chua và nước mắm ớt."),
                    spec("Sò huyết đầm Ô Loan", "120.000 – 220.000 ₫", "Nướng mọi hoặc rang me dọc đầm Ô Loan.")
            );
            case "mui ne", "binh thuan" -> guide(
                    stay("300.000 – 750.000 ₫/đêm", "900.000 – 2.500.000 ₫/đêm",
                            "Dọc đường Nguyễn Đình Chiểu tập trung nhiều resort sát biển và quán hải sản bờ kè."),
                    spec("Bánh căn Phan Thiết", "35.000 – 55.000 ₫", "Ăn cùng nước cá kho, xíu mại và da heo."),
                    spec("Lẩu thả Mũi Né", "250.000 – 400.000 ₫/nồi", "Cá mai tươi ăn kèm rau, bún và nước lèo ngọt thanh."),
                    spec("Bánh quai vạc & răng mực nướng", "25.000 – 55.000 ₫", "Món ăn vặt buổi chiều ven biển Phan Thiết."),
                    spec("Hải sản bờ kè Mũi Né", "160.000 – 350.000 ₫/người", "Nhiều quán bình dân sát biển, nên xem bảng giá trước.")
            );
            case "ninh thuan" -> guide(
                    stay("250.000 – 600.000 ₫/đêm", "700.000 – 1.800.000 ₫/đêm",
                            "TP. Phan Rang gần biển Ninh Chữ; khu Vĩnh Hy có nhiều homestay nhìn ra vịnh."),
                    spec("Bánh căn – bánh xèo Phan Rang", "35.000 – 60.000 ₫", "Đa dạng nhân hải sản chấm mắm nêm, mắm đậu phộng."),
                    spec("Thịt cừu nướng Ninh Thuận", "150.000 – 260.000 ₫/món", "Thịt cừu địa phương mềm ngọt, ít mùi."),
                    spec("Cơm gà Phan Rang", "40.000 – 60.000 ₫", "Gà ta săn chắc ăn kèm nước mắm tỏi ớt."),
                    spec("Nho tươi & mật nho", "40.000 – 90.000 ₫/kg", "Thưởng thức trực tiếp tại vườn nho Thái An.")
            );
            case "quang binh" -> guide(
                    stay("250.000 – 550.000 ₫/đêm", "700.000 – 1.700.000 ₫/đêm",
                            "TP. Đồng Hới sát biển Nhật Lệ; khu Phong Nha tiện khám phá động và suối."),
                    spec("Cháo canh Quảng Bình", "30.000 – 45.000 ₫", "Sợi bánh mì hoặc bột gạo ăn với cá lóc, tôm và ram giòn."),
                    spec("Bánh bột lọc lá chuối", "25.000 – 45.000 ₫", "Nhân tôm sông mộc nhĩ, gói lá hấp nóng."),
                    spec("Gà nướng chấm muối cheo", "220.000 – 320.000 ₫/con", "Đặc sản khu vực Phong Nha – Kẻ Bàng."),
                    spec("Khoai deo & mực nhảy Nhật Lệ", "120.000 – 250.000 ₫", "Đặc sản biển và quà mang về.")
            );
            case "an giang" -> guide(
                    stay("220.000 – 500.000 ₫/đêm", "600.000 – 1.400.000 ₫/đêm",
                            "Châu Đốc gần Miếu Bà Chúa Xứ và thuận tiện đi Rừng tràm Trà Sư."),
                    spec("Bún cá Châu Đốc", "35.000 – 55.000 ₫", "Cá lóc đồng vàng nghệ, nước dùng thơm ngải bún, ăn cùng bông điên điển."),
                    spec("Lẩu mắm Châu Đốc", "180.000 – 320.000 ₫/nồi", "Đậm vị mắm cá linh, nhiều rau đồng miền Tây."),
                    spec("Bò nướng Tri Tôn & gỏi sầu đâu", "100.000 – 180.000 ₫", "Hương vị đặc trưng vùng Bảy Núi."),
                    spec("Thốt nốt lạnh", "20.000 – 35.000 ₫", "Thức uống ngọt mát giải nhiệt dọc đường đi Trà Sư.")
            );
            case "dong thap" -> guide(
                    stay("220.000 – 480.000 ₫/đêm", "550.000 – 1.300.000 ₫/đêm",
                            "Sa Đéc tiện thăm Làng hoa và nhà cổ; Cao Lãnh gần khu Xẻo Quýt và Tràm Chim."),
                    spec("Hủ tiếu Sa Đéc", "30.000 – 50.000 ₫", "Sợi hủ tiếu trắng mềm, ăn khô kèm nước sốt đặc trưng."),
                    spec("Cá lóc nướng trui cuốn lá sen", "150.000 – 230.000 ₫", "Món ngon nổi tiếng vùng Đồng Tháp Mười."),
                    spec("Lẩu cá linh bông điên điển", "180.000 – 280.000 ₫/nồi", "Đặc sản mùa nước nổi ngọt thanh."),
                    spec("Nem Lai Vung", "45.000 – 70.000 ₫/chục", "Quà đặc sản chua ngọt giòn sần sật.")
            );
            case "ca mau" -> guide(
                    stay("220.000 – 500.000 ₫/đêm", "600.000 – 1.400.000 ₫/đêm",
                            "TP. Cà Mau nhiều lựa chọn ăn ở; khu Đất Mũi có homestay sinh thái rừng ngập mặn."),
                    spec("Cua Cà Mau hấp / rang me", "250.000 – 500.000 ₫/người", "Cua thịt chắc, gạch béo nổi tiếng cả nước."),
                    spec("Lẩu mắm U Minh", "200.000 – 350.000 ₫/nồi", "Ăn kèm đọt choại, bông súng và cá đồng."),
                    spec("Cá thòi lòi nướng muối ớt", "100.000 – 160.000 ₫", "Đặc sản độc đáo của vùng bãi bồi Đất Mũi."),
                    spec("Bánh tằm cay Cà Mau", "30.000 – 50.000 ₫", "Sợi bánh tằm chan nước cà ri gà cay nồng.")
            );
            case "nghe an" -> guide(
                    stay("220.000 – 500.000 ₫/đêm", "600.000 – 1.500.000 ₫/đêm",
                            "TP. Vinh tiện đi Kim Liên; bãi biển Cửa Lò phù hợp nghỉ dưỡng mùa hè."),
                    spec("Cháo lươn / Miến lươn xứ Nghệ", "35.000 – 55.000 ₫", "Lươn đồng xào nghệ ớt cay thơm ăn kèm bánh mướt."),
                    spec("Bánh mướt Nghệ An", "25.000 – 45.000 ₫", "Ăn cùng chả ram, xáo vịt hoặc súp lươn."),
                    spec("Mực nhảy Cửa Lò", "180.000 – 320.000 ₫", "Mực tươi đánh bắt trong đêm, hấp bia rất ngọt.")
            );
            case "thanh hoa" -> guide(
                    stay("250.000 – 550.000 ₫/đêm", "700.000 – 1.800.000 ₫/đêm",
                            "Sầm Sơn tiện nghỉ biển; Pù Luông hợp nghỉ homestay giữa ruộng bậc thang."),
                    spec("Nem chua Thanh Hóa", "40.000 – 70.000 ₫/chục", "Thơm mùi lá đinh lăng, tỏi ớt, hợp mua làm quà."),
                    spec("Bánh cuốn & chả tôm", "30.000 – 50.000 ₫", "Chả tôm nướng than hoa thơm lừng ăn kèm rau sống."),
                    spec("Vịt Cổ Lũng nướng (Pù Luông)", "200.000 – 300.000 ₫/con", "Thịt chắc thơm lá mắc mật.")
            );
            case "dak lak", "gia lai", "kon tum", "dak nong" -> guide(
                    stay("250.000 – 550.000 ₫/đêm", "650.000 – 1.600.000 ₫/đêm",
                            "Nghỉ tại trung tâm thành phố tiện ăn đặc sản; gần hồ hoặc thác hợp nghỉ sinh thái."),
                    spec("Bún đỏ / Phở khô Tây Nguyên", "35.000 – 55.000 ₫", "Món ăn sáng đặc trưng đậm vị phố núi."),
                    spec("Gà nướng cơm lam", "220.000 – 350.000 ₫/phần", "Gà bản nướng than ăn kèm cơm lam và muối lá é."),
                    spec("Gỏi lá Tây Nguyên", "120.000 – 200.000 ₫/mẹt", "Hàng chục loại lá rừng cuốn thịt, tôm chấm hèm rượu."),
                    spec("Cà phê Tây Nguyên rang xay", "25.000 – 50.000 ₫", "Đậm hương vị Robusta nguyên bản.")
            );
            case "son la", "dien bien", "lai chau", "yen bai", "hoa binh" -> guide(
                    stay("220.000 – 550.000 ₫/đêm", "600.000 – 1.500.000 ₫/đêm",
                            "Homestay nhà sàn bản địa thoáng mát và có sẵn bữa cơm đặc sản vùng cao."),
                    spec("Cá suối nướng pa pỉnh tộp", "150.000 – 250.000 ₫", "Cá nướng kẹp tre ướp mắc khén, hạt dổi thơm lừng."),
                    spec("Bê chao / Thịt trâu gác bếp", "140.000 – 250.000 ₫", "Đặc sản nổi tiếng vùng Tây Bắc."),
                    spec("Xôi nếp nương & gà đồi nướng", "120.000 – 220.000 ₫", "Dẻo thơm, rất hợp ăn theo nhóm.")
            );
            case "ben tre", "tien giang", "vinh long", "tra vinh", "soc trang", "bac lieu", "hau giang", "long an" -> guide(
                    stay("220.000 – 500.000 ₫/đêm", "550.000 – 1.300.000 ₫/đêm",
                            "Chọn khách sạn trung tâm tiện ăn tối hoặc homestay miệt vườn ven sông yên tĩnh."),
                    spec("Bún nước lèo / Bún mắm miền Tây", "35.000 – 55.000 ₫", "Đậm đà hương vị mắm bò hóc, cá lóc, heo quay."),
                    spec("Cá tai tượng chiên xù", "150.000 – 230.000 ₫/con", "Cuốn bánh tráng, bún tươi và rau vườn chấm mắm me."),
                    spec("Bánh xèo & bánh khọt miền Tây", "40.000 – 75.000 ₫", "Giòn rụm ăn kèm nhiều loại rau vườn địa phương."),
                    spec("Kẹo dừa / Bánh pía đặc sản", "45.000 – 90.000 ₫/hộp", "Đặc sản nổi tiếng mua về làm quà.")
            );
            case "tay ninh", "dong nai", "binh duong", "binh phuoc" -> guide(
                    stay("250.000 – 550.000 ₫/đêm", "650.000 – 1.600.000 ₫/đêm",
                            "Chọn khu trung tâm thành phố hoặc gần khu du lịch sinh thái để tiện di chuyển."),
                    spec("Bánh tráng phơi sương cuốn thịt", "65.000 – 110.000 ₫", "Bánh tráng dẻo mềm ăn cùng hàng chục loại rau rừng."),
                    spec("Bánh canh Trảng Bàng", "45.000 – 65.000 ₫", "Sợi bánh mềm dai, giò heo luộc trắng ngọt nước."),
                    spec("Bò tơ nướng / Lẩu lá giang", "160.000 – 280.000 ₫", "Món ngon phổ biến khi đi nhóm ở Đông Nam Bộ.")
            );
            case "bac ninh" -> guide(
                    stay("250.000 – 550.000 ₫/đêm", "700.000 – 1.800.000 ₫/đêm",
                            "Nghỉ tại TP. Bắc Ninh hoặc Từ Sơn gần Đền Đô, thuận tiện đi chùa Dâu, chùa Bút Tháp."),
                    spec("Bánh phu thê Đình Bảng", "30.000 – 50.000 ₫/cặp", "Vỏ dẻo trong nhân đậu xanh dừa nạo, đặc sản lễ hội Kinh Bắc."),
                    spec("Nem Bùi Ninh Xá", "40.000 – 70.000 ₫/quả", "Thịt và bì trộn thính thơm bùi cuốn lá sung chấm tương ớt."),
                    spec("Cháo cá Tích Nghi", "40.000 – 60.000 ₫", "Cháo cá chép nấu nguyên con ăn kèm rau cải cúc, thì là."),
                    spec("Bánh tẻ làng Chờ", "10.000 – 15.000 ₫/chiếc", "Bánh nóng dẻo thơm nhân thịt mộc nhĩ.")
            );
            case "bac giang" -> guide(
                    stay("220.000 – 500.000 ₫/đêm", "600.000 – 1.500.000 ₫/đêm",
                            "TP. Bắc Giang tiện đi chùa Vĩnh Nghiêm; khu Tây Yên Tử có homestay gần chân núi."),
                    spec("Bánh đa Kế", "20.000 – 35.000 ₫/chiếc", "Bánh đa nướng vừng lạc giòn thơm nổi tiếng đất Bắc Giang."),
                    spec("Mì Chũ Lục Ngạn", "35.000 – 55.000 ₫/kg", "Sợi mì gạo dai mềm không nát, hợp mua làm quà hoặc nấu gà."),
                    spec("Xôi trứng kiến & gà đồi Yên Thế", "150.000 – 260.000 ₫", "Gà đồi chắc thịt nướng hoặc luộc ăn cùng xôi nếp thơm."),
                    spec("Vải thiều Lục Ngạn (mùa hè)", "30.000 – 60.000 ₫/kg", "Ngon nhất từ cuối tháng 5 đến tháng 7.")
            );
            case "bac kan" -> guide(
                    stay("200.000 – 450.000 ₫/đêm", "500.000 – 1.100.000 ₫/đêm",
                            "Homestay nhà sàn bản Pác Ngòi ngay sát hồ Ba Bể thuận tiện đi thuyền buổi sáng."),
                    spec("Cá nướng hồ Ba Bể", "80.000 – 150.000 ₫/đĩa", "Cá nhỏ đánh bắt tự nhiên tại hồ kẹp tre nướng than thơm giòn."),
                    spec("Lạp xưởng hun khói & thịt treo gác bếp", "150.000 – 260.000 ₫", "Đặc sản vùng cao đậm mùi khói bếp và gừng đá."),
                    spec("Bánh coóc mò & xôi Đăm Đeng", "20.000 – 40.000 ₫", "Món ăn truyền thống của đồng bào Tày quanh hồ Ba Bể.")
            );
            case "ha nam" -> guide(
                    stay("250.000 – 550.000 ₫/đêm", "700.000 – 1.800.000 ₫/đêm",
                            "Nghỉ tại TP. Phủ Lý tiện ăn uống hoặc khu nghỉ dưỡng gần quần thể chùa Tam Chúc."),
                    spec("Bánh cuốn chả nướng Phủ Lý", "35.000 – 55.000 ₫", "Bánh cuốn nguội mềm ăn kèm chả nướng than hoa và mắm đu đủ."),
                    spec("Cá kho làng Vũ Đại", "350.000 – 600.000 ₫/niêu", "Cá trắm đen kho niêu đất 12 tiếng đậm đà, nổi tiếng mua làm quà."),
                    spec("Bún cá rô đồng Hà Nam", "35.000 – 50.000 ₫", "Nước dùng ngọt thanh, cá rô chiên giòn ăn cùng rau cải.")
            );
            case "ha tinh" -> guide(
                    stay("220.000 – 500.000 ₫/đêm", "600.000 – 1.500.000 ₫/đêm",
                            "Nghỉ tại TP. Hà Tĩnh tiện di chuyển hoặc khách sạn sát bãi biển Thiên Cầm mùa hè."),
                    spec("Mực nhảy Vũng Áng / Thiên Cầm", "180.000 – 320.000 ₫", "Mực tươi sống hấp gừng hoặc gỏi mù tạt cực giòn ngọt."),
                    spec("Gỏi cá đục Xuân Nghi", "120.000 – 200.000 ₫", "Cá đục tươi cuốn lá sung, đinh lăng chấm nước lèo béo bùi."),
                    spec("Kẹo cu đơ Hà Tĩnh", "45.000 – 75.000 ₫/hộp", "Bánh đa kẹp mật mía, đậu phộng và gừng cay, hợp uống trà xanh."),
                    spec("Bánh bèo Hà Tĩnh", "25.000 – 40.000 ₫", "Vỏ bột lọc trong dai nhân tôm thịt xào hành phi.")
            );
            case "hai duong" -> guide(
                    stay("220.000 – 500.000 ₫/đêm", "600.000 – 1.500.000 ₫/đêm",
                            "TP. Hải Dương tiện ăn uống; Chí Linh thuận tiện tham quan Côn Sơn – Kiếp Bạc."),
                    spec("Bún cá rô đồng Hải Dương", "35.000 – 50.000 ₫", "Cá rô gỡ xương chiên giòn, nước dùng thanh nhẹ cho bữa sáng."),
                    spec("Bánh đậu xanh & bánh gai Ninh Giang", "40.000 – 80.000 ₫/hộp", "Đặc sản truyền thống nổi tiếng bậc nhất xứ Đông."),
                    spec("Chả rươi Tứ Kỳ (mùa thu)", "150.000 – 250.000 ₫", "Thơm mùi vỏ quýt, thì là, ngon nhất tháng 9–11 âm lịch.")
            );
            case "hung yen" -> guide(
                    stay("220.000 – 500.000 ₫/đêm", "600.000 – 1.400.000 ₫/đêm",
                            "TP. Hưng Yên gần quần thể di tích Phố Hiến và hồ Bán Nguyệt thoáng mát."),
                    spec("Bún thang lươn Phố Hiến", "40.000 – 65.000 ₫", "Lươn đồng chiên giòn kết hợp giò, trứng, thịt ba chỉ và mắm tôm."),
                    spec("Gà Đông Tảo", "250.000 – 450.000 ₫/món", "Đặc sản tiến vua thịt chắc giòn, chế biến hấp lá chanh hoặc xào lăn."),
                    spec("Nhãn lồng & chè hạt sen long nhãn", "30.000 – 70.000 ₫", "Hương vị thanh ngọt đặc trưng đất Hưng Yên.")
            );
            case "lang son" -> guide(
                    stay("220.000 – 500.000 ₫/đêm", "600.000 – 1.500.000 ₫/đêm",
                            "Trung tâm TP. Lạng Sơn gần chợ Đông Kinh, động Tam Thanh và Thành nhà Mạc."),
                    spec("Vịt quay lá mắc mật Lạng Sơn", "220.000 – 300.000 ₫/con", "Da vàng óng giòn rụm, thơm nồng lá mắc mật và nước chấm đặc biệt."),
                    spec("Phở chua Lạng Sơn", "40.000 – 55.000 ₫", "Trộn thịt xá xíu, khoai môn chiên sợi, gan rán và sốt chua ngọt."),
                    spec("Khâu nhục & bánh cuốn trứng", "35.000 – 150.000 ₫", "Món ăn đặc sắc xứ Lạng, rất hợp khí hậu mát lạnh."),
                    spec("Bánh áp chao", "15.000 – 25.000 ₫", "Bánh nếp nhân thịt vịt chiên nóng giòn chấm nước mắm đu đủ.")
            );
            case "nam dinh" -> guide(
                    stay("220.000 – 500.000 ₫/đêm", "600.000 – 1.500.000 ₫/đêm",
                            "Trung tâm TP. Nam Định tiện foodtour và thăm Đền Trần; khu Giao Thủy gần VQG Xuân Thủy."),
                    spec("Phở bò gia truyền Nam Định", "40.000 – 60.000 ₫", "Cái nôi phở bò Việt, nước dùng đậm đà thơm gừng nướng và nước mắm."),
                    spec("Bánh xíu páo Thành Nam", "12.000 – 18.000 ₫/chiếc", "Vỏ nướng ngàn lớp nhân thịt xá xíu và trứng cút thơm bùi."),
                    spec("Nem nắm Giao Thủy", "50.000 – 80.000 ₫/quả", "Thịt và bì trộn thính gạo cuốn lá sung chấm nước mắm tỏi ớt."),
                    spec("Bánh cuốn làng Kênh & xôi xíu", "25.000 – 45.000 ₫", "Món ăn sáng và ăn đêm đặc trưng của người Nam Định.")
            );
            case "phu tho" -> guide(
                    stay("220.000 – 500.000 ₫/đêm", "650.000 – 1.600.000 ₫/đêm",
                            "TP. Việt Trì gần Khu di tích Đền Hùng; huyện Tân Sơn có homestay gần đồi chè Long Cốc."),
                    spec("Thịt chua Thanh Sơn", "55.000 – 85.000 ₫/hộp", "Thịt lợn mán lên men thính ngô ăn cuốn lá ổi, lá sung."),
                    spec("Cá lăng sông Lô Việt Trì", "180.000 – 320.000 ₫", "Chế biến chả cá, om chuối đậu hoặc lẩu cá lăng chắc thịt."),
                    spec("Bánh tai & cơm nắm lá cọ", "20.000 – 45.000 ₫", "Món ăn dân dã mộc mạc vùng Đất Tổ.")
            );
            case "quang ngai" -> guide(
                    stay("250.000 – 550.000 ₫/đêm", "650.000 – 1.600.000 ₫/đêm",
                            "Nghỉ tại TP. Quảng Ngãi tiện ra cảng Sa Kỳ; trên đảo Lý Sơn nên chọn homestay gần biển."),
                    spec("Don sông Trà Quảng Ngãi", "25.000 – 40.000 ₫", "Nước luộc don ngọt thanh ăn cùng bánh tráng nướng bẻ vụn và hành tây."),
                    spec("Cá bống sông Trà kho tiêu", "90.000 – 150.000 ₫/hũ", "Đặc sản nổi tiếng ăn cùng cơm nóng hoặc mua làm quà."),
                    spec("Ram bắp & bún cá ngừ", "30.000 – 55.000 ₫", "Món ăn chiều và sáng quen thuộc của người dân Quảng Ngãi."),
                    spec("Gỏi tỏi & hải sản đảo Lý Sơn", "140.000 – 300.000 ₫", "Cua huỳnh đế, ốc tượng và gỏi thân tỏi đặc trưng đảo núi lửa.")
            );
            case "quang tri" -> guide(
                    stay("220.000 – 480.000 ₫/đêm", "550.000 – 1.300.000 ₫/đêm",
                            "TP. Đông Hà thuận tiện kết nối Thành cổ Quảng Trị, Địa đạo Vịnh Mốc và biển Cửa Tùng."),
                    spec("Cháo bột cá lóc (bánh canh)", "25.000 – 45.000 ₫", "Sợi bột gạo mềm ăn kèm cá lóc đồng kho tiêu cay ấm."),
                    spec("Bún hến Mai Xá", "20.000 – 35.000 ₫", "Hến sông Thạch Hãn xào thơm ăn cùng gừng giã và rau sống."),
                    spec("Thịt trâu lá trơng", "140.000 – 240.000 ₫", "Thịt trâu nướng hoặc xào lá trơng cay thơm đặc trưng Quảng Trị.")
            );
            case "thai binh" -> guide(
                    stay("220.000 – 480.000 ₫/đêm", "600.000 – 1.400.000 ₫/đêm",
                            "Nghỉ tại TP. Thái Bình tiện thăm Chùa Keo và xuất phát sớm ngắm bình minh Biển Vô Cực."),
                    spec("Canh cá rô Quỳnh Côi", "35.000 – 55.000 ₫", "Bánh đa sợi nhỏ nấu nước dùng cá rô đồng ngọt thanh với cải cúc."),
                    spec("Gỏi nhệch Diêm Điền", "150.000 – 260.000 ₫", "Cá nhệch tươi trộn thính ăn kèm chẻo đậm đà và rau thơm."),
                    spec("Bánh cáy Làng Nguyễn", "40.000 – 70.000 ₫/hộp", "Đặc sản tiến vua dẻo bùi vị gừng, lạc, vừng mua làm quà.")
            );
            case "thai nguyen" -> guide(
                    stay("220.000 – 500.000 ₫/đêm", "600.000 – 1.500.000 ₫/đêm",
                            "TP. Thái Nguyên gần Bảo tàng Văn hóa các dân tộc; khu Hồ Núi Cốc có resort ven hồ."),
                    spec("Trà Tân Cương Thái Nguyên", "80.000 – 250.000 ₫/gói", "Đệ nhất danh trà hương cốm non, tiền chát hậu ngọt."),
                    spec("Bánh chưng Bờ Đậu & cơm lam Định Hóa", "35.000 – 75.000 ₫", "Nếp dẻo thơm hương lá dong và ống tre vùng trung du."),
                    spec("Tôm cuốn thịt & bánh coóc mò", "40.000 – 90.000 ₫", "Món ăn vặt và đặc sản địa phương dễ tìm quanh trung tâm.")
            );
            case "tuyen quang" -> guide(
                    stay("220.000 – 480.000 ₫/đêm", "550.000 – 1.300.000 ₫/đêm",
                            "TP. Tuyên Quang gần sông Lô; khu Na Hang – Lâm Bình có homestay nhà sàn ven hồ sinh thái."),
                    spec("Gỏi cá bỗng sông Lô", "150.000 – 250.000 ₫", "Thịt cá ngọt chắc ăn kèm lá rừng và nước chấm bỗng chua thanh."),
                    spec("Bánh gai Chiêm Hóa", "15.000 – 25.000 ₫/chiếc", "Vỏ đen bóng mềm dẻo từ lá gai, nhân đậu xanh dừa béo thơm."),
                    spec("Cơm lam & thịt lợn đen Na Hang", "120.000 – 220.000 ₫", "Đặc sản miền sơn cước thích hợp đi theo nhóm.")
            );
            case "vinh phuc" -> guide(
                    stay("280.000 – 700.000 ₫/đêm", "800.000 – 2.200.000 ₫/đêm",
                            "Thị trấn Tam Đảo nhiều homestay ngắm mây; khu hồ Đại Lải phù hợp nghỉ dưỡng gia đình."),
                    spec("Ngọn su su Tam Đảo xào tỏi", "40.000 – 70.000 ₫/đĩa", "Rau bản địa giòn ngọt đặc trưng khí hậu mát lạnh Tam Đảo."),
                    spec("Gà đồi nướng / bọc đất sét", "240.000 – 360.000 ₫/con", "Thịt gà chắc ngọt ăn kèm xôi nếp và muối chanh ớt."),
                    spec("Bò tái kiến đốt & cá thính Lập Thạch", "150.000 – 260.000 ₫", "Món đặc sản độc đáo của ẩm thực Vĩnh Phúc.")
            );
            default -> guide(
                    stay("250.000 – 550.000 ₫/đêm", "650.000 – 1.600.000 ₫/đêm",
                            "Ưu tiên chọn chỗ nghỉ gần trung tâm hoặc gần cụm điểm tham quan chính để giảm thời gian di chuyển."),
                    spec("Đặc sản địa phương & món nước sáng", "35.000 – 60.000 ₫", "Hỏi người dân hoặc xem đánh giá quanh trung tâm để tìm quán bản địa ngon."),
                    spec("Mâm cơm địa phương theo nhóm", "100.000 – 200.000 ₫/người", "Tiết kiệm và thử được nhiều món đặc trưng vùng miền."),
                    spec("Cà phê & ăn vặt buổi tối", "25.000 – 55.000 ₫", "Khám phá khu chợ đêm hoặc quảng trường trung tâm.")
            );
        };
    }

    private static AreaGuide guide(StayEstimate stay, Specialty... specialties) {
        return new AreaGuide(List.of(specialties), stay);
    }

    private static StayEstimate stay(String budgetRange, String hotelRange, String areaTip) {
        return new StayEstimate(budgetRange, hotelRange, areaTip);
    }

    private static Specialty spec(String name, String price, String note) {
        return new Specialty(name, price, note);
    }

    private RegionalGuide() {}
}
