"""
Source data for the AutoHive vehicle catalogue and DEMO listings.

Everything in DEMO_* is fictional: sellers, registration numbers, prices, odometer readings and descriptions are
invented for development. Catalogue specs are indicative reference values and must be checked against manufacturer
documents before they are relied on.

Run order:  fetch_images.py  ->  generate_sql.py
"""

# ---- reference tiers (kept simple on purpose) --------------------------------------------------------------------
SAFETY = {
    1: ["Dual front airbags", "ABS with EBD", "Rear parking sensors"],
    2: ["Dual front airbags", "Side and curtain airbags", "ABS with EBD", "Electronic stability control",
        "Hill-hold assist", "ISOFIX child-seat anchors", "Rear parking sensors"],
    3: ["6 airbags", "ABS with EBD", "Electronic stability control", "Hill-hold assist", "Traction control",
        "ISOFIX child-seat anchors", "360-degree or surround camera (variant dependent)", "Tyre pressure monitoring"],
}
FEATURES = {
    1: ["Power windows", "Central locking", "Air conditioning", "Bluetooth audio"],
    2: ["Touchscreen infotainment", "Apple CarPlay and Android Auto", "Reverse camera", "Automatic headlamps",
        "Alloy wheels", "Steering-mounted controls"],
    3: ["Touchscreen infotainment", "Apple CarPlay and Android Auto", "Automatic climate control", "Cruise control",
        "Sunroof (variant dependent)", "Keyless entry and push-button start", "Alloy wheels", "Reverse camera"],
}

# ---- catalogue: brand -> models -> variants ---------------------------------------------------------------------
# variant tuple: (name, fuel, transmission, cc, kmpl, power_ps, seats, safety_tier, feature_tier)
P, D = "PETROL", "DIESEL"
MT, AT = "MANUAL", "AUTOMATIC"

CATALOGUE = [
    ("Maruti Suzuki", "maruti-suzuki", True, [
        ("Swift", "swift", "HATCHBACK", [("LXi Petrol MT", P, MT, 1197, 22.4, 82, 5, 1, 1), ("ZXi AMT Petrol", P, AT, 1197, 22.6, 82, 5, 2, 2)]),
        ("Baleno", "baleno", "HATCHBACK", [("Zeta Petrol MT", P, MT, 1197, 22.4, 83, 5, 2, 2)]),
        ("Brezza", "brezza", "SUV", [("VXi Petrol MT", P, MT, 1462, 17.4, 103, 5, 2, 2), ("ZXi AT Petrol", P, AT, 1462, 19.8, 103, 5, 2, 3)]),
        ("Dzire", "dzire", "SEDAN", [("VXi Petrol MT", P, MT, 1197, 22.4, 82, 5, 1, 2)]),
        ("Ertiga", "ertiga", "MUV", [("VXi Petrol MT", P, MT, 1462, 20.5, 103, 7, 2, 2)]),
    ]),
    ("Hyundai", "hyundai", True, [
        ("i20", "i20", "HATCHBACK", [("Sportz Petrol MT", P, MT, 1197, 20.4, 83, 5, 2, 2)]),
        ("Creta", "creta", "SUV", [("SX Diesel MT", D, MT, 1493, 21.4, 115, 5, 2, 3), ("SX Petrol MT", P, MT, 1497, 16.8, 115, 5, 2, 3)]),
        ("Venue", "venue", "SUV", [("S Petrol MT", P, MT, 1197, 18.2, 83, 5, 1, 2)]),
        ("Verna", "verna", "SEDAN", [("SX Petrol MT", P, MT, 1497, 18.5, 115, 5, 2, 3)]),
        ("Grand i10 Nios", "grand-i10-nios", "HATCHBACK", [("Sportz Petrol MT", P, MT, 1197, 20.7, 83, 5, 1, 2)]),
    ]),
    ("Tata", "tata", True, [
        ("Nexon", "nexon", "SUV", [("XZ+ Petrol MT", P, MT, 1199, 17.6, 120, 5, 2, 3), ("XZ Diesel MT", D, MT, 1497, 21.5, 110, 5, 2, 2)]),
        ("Harrier", "harrier", "SUV", [("XZ Diesel MT", D, MT, 1956, 16.4, 170, 5, 3, 3)]),
        ("Punch", "punch", "SUV", [("Adventure Petrol MT", P, MT, 1199, 20.1, 86, 5, 2, 2)]),
    ]),
    ("Honda", "honda", True, [
        ("City", "city", "SEDAN", [("VX Petrol MT", P, MT, 1498, 17.8, 121, 5, 2, 3), ("ZX CVT Petrol", P, AT, 1498, 18.4, 121, 5, 3, 3)]),
        ("Amaze", "amaze", "SEDAN", [("VX Petrol MT", P, MT, 1199, 18.6, 90, 5, 1, 2)]),
    ]),
    ("Toyota", "toyota", True, [
        ("Innova Crysta", "innova-crysta", "MUV", [("2.4 GX Diesel MT", D, MT, 2393, 15.1, 150, 7, 2, 2)]),
        ("Fortuner", "fortuner", "SUV", [("2.8 4x2 Diesel AT", D, AT, 2755, 10.0, 204, 7, 3, 3)]),
        ("Glanza", "glanza", "HATCHBACK", [("G Petrol MT", P, MT, 1197, 22.4, 83, 5, 2, 2)]),
    ]),
    ("Kia", "kia", True, [
        ("Seltos", "seltos", "SUV", [("HTX Petrol MT", P, MT, 1497, 16.8, 115, 5, 2, 3)]),
        ("Sonet", "sonet", "SUV", [("HTK+ Petrol MT", P, MT, 1197, 18.4, 83, 5, 2, 2)]),
        ("Carens", "carens", "MUV", [("Premium Petrol MT", P, MT, 1497, 16.5, 115, 7, 2, 2)]),
    ]),
    ("Mahindra", "mahindra", True, [
        ("XUV700", "xuv700", "SUV", [("AX7 Diesel AT", D, AT, 2184, 16.0, 185, 7, 3, 3)]),
        ("Thar", "thar", "SUV", [("LX Diesel 4x4 MT", D, MT, 2184, 15.2, 130, 4, 2, 2)]),
        ("Scorpio-N", "scorpio-n", "SUV", [("Z8 Diesel MT", D, MT, 2184, 15.4, 175, 7, 3, 3)]),
    ]),
    ("Volkswagen", "volkswagen", True, [
        ("Polo", "polo", "HATCHBACK", [("Highline Plus Petrol MT", P, MT, 999, 17.2, 75, 5, 2, 2)]),
        ("Taigun", "taigun", "SUV", [("GT Petrol AT", P, AT, 1498, 18.2, 150, 5, 3, 3)]),
    ]),
    ("Skoda", "skoda", True, [
        ("Slavia", "slavia", "SEDAN", [("Style Petrol AT", P, AT, 1498, 18.7, 150, 5, 3, 3)]),
        ("Kushaq", "kushaq", "SUV", [("Style Petrol MT", P, MT, 999, 19.2, 115, 5, 3, 3)]),
    ]),
    ("BMW", "bmw", True, [
        ("3 Series", "3-series", "SEDAN", [("320d Luxury Line", D, AT, 1995, 19.6, 190, 5, 3, 3)]),
        ("X1", "x1", "SUV", [("sDrive20d xLine", D, AT, 1995, 20.6, 190, 5, 3, 3)]),
    ]),
    ("Mercedes-Benz", "mercedes-benz", True, [
        ("C-Class", "c-class", "SEDAN", [("C 220d Prime", D, AT, 1950, 19.4, 194, 5, 3, 3)]),
        ("GLA", "gla", "SUV", [("200 Sport Petrol", P, AT, 1595, 17.9, 156, 5, 3, 3)]),
    ]),
    ("Audi", "audi", True, [
        ("A4", "a4", "SEDAN", [("35 TDI Premium Plus", D, AT, 1968, 17.0, 190, 5, 3, 3)]),
        ("Q3", "q3", "SUV", [("35 TDI quattro Premium Plus", D, AT, 1968, 16.3, 150, 5, 3, 3)]),
    ]),
]

# image key -> where to find representative photographs on Wikimedia Commons.
#   cats:      curated Commons categories (most reliable, generation specific)
#   search:    fallback text search; title_re must match the file title
# A listing uses its model slug as image key unless it sets img= (e.g. previous-generation photos).
IMAGE_SOURCES = {
    "swift": {"cats": ["Suzuki Swift (2017)"]},
    "baleno": {"cats": ["Suzuki Baleno (2015)"]},
    "brezza": {"cats": ["Suzuki Vitara Brezza"], "prefer": [r"2022 Maruti", r"2016 Suzuki Vitara Brezza ZDi\+"]},
    "dzire": {"cats": ["Suzuki Dzire (2017)", "Maruti Dzire (2017)"]},
    "ertiga": {"cats": ["Suzuki Ertiga (2nd generation)"]},
    "i20": {"cats": ["Hyundai i20 (BC3)"], "prefer": [r"2020 Hyundai i20 1\.2"]},
    "creta": {"cats": ["Hyundai Creta (SU2)"]},
    "creta-gs": {"cats": ["Hyundai Creta (GS)"]},
    "venue": {"cats": ["Hyundai Venue"]},
    "verna": {"cats": ["Hyundai Verna (RC)"]},
    "grand-i10-nios": {"cats": ["Hyundai i10 (AI3)"]},
    "nexon": {"cats": ["Tata Nexon"]},
    "punch": {"cats": ["Tata Punch"]},
    "city": {"cats": ["Honda City (6th generation)"]},
    "amaze": {"cats": ["Honda Amaze (2018)"]},
    "innova-crysta": {"cats": ["Toyota Innova (AN140)"], "search": "Toyota Innova Crysta", "title_re": r"Crysta"},
    "fortuner": {"cats": ["Toyota Fortuner (AN150/AN160, 2015)", "Toyota Fortuner (AN150/AN160, 2020)"]},
    "glanza": {"cats": ["Toyota Glanza (second generation)", "Toyota Glanza (first generation)"]},
    "seltos": {"cats": ["Kia Seltos (SP2)"]},
    "sonet": {"cats": ["Kia Sonet"]},
    "carens": {"cats": ["Kia Carens (KY)"]},
    "xuv700": {"cats": ["Mahindra XUV700"]},
    "thar": {"cats": ["Mahindra Thar (2nd generation)"]},
    "polo": {"cats": ["Volkswagen Polo V (2014)"]},
    "taigun": {"cats": ["Volkswagen Taigun"]},
    "slavia": {"cats": ["\u0160koda Slavia"], "search": "Skoda Slavia sedan", "title_re": r"Slavia(?!.*(bike|bicycle|cycle))"},
    "kushaq": {"cats": ["\u0160koda Kushaq"]},
    "3-series": {"cats": ["BMW G20"]},
    "x1": {"cats": ["BMW F48"]},
    "c-class": {"cats": ["Mercedes-Benz W205 (2018)", "Mercedes-Benz W205 (2014)"]},
    "gla": {"cats": ["Mercedes-Benz X156 (2017)"]},
    "a4": {"cats": ["Audi A4 B9 sedans"]},
    "q3": {"cats": ["Audi Q3 F3"]},
}

# ---- demo sellers (fictional) ------------------------------------------------------------------------------------
# key, display name, email local part, phone, business name (None = individual), city
SELLERS = [
    ("ravi", "Ravi Kumar", "ravi.k", "+916000000001", None, "Hyderabad"),
    ("meera", "Meera Nair", "meera.n", "+916000000002", None, "Kochi"),
    ("arjun", "Arjun Mehta", "arjun.m", "+916000000003", None, "Mumbai"),
    ("sana", "Sana Sheikh", "sana.s", "+916000000004", None, "Bengaluru"),
    ("vikram", "Vikram Singh", "vikram.s", "+916000000005", None, "Delhi"),
    ("priya", "Priya Iyer", "priya.i", "+916000000006", None, "Chennai"),
    ("d_apex", "Apex Pre-Owned Cars", "apex.cars", "+916000000011", "Apex Pre-Owned Cars (demo)", "Hyderabad"),
    ("d_metro", "Metro Motors", "metro.motors", "+916000000012", "Metro Motors (demo)", "Mumbai"),
    ("d_royal", "Royal Wheels", "royal.wheels", "+916000000013", "Royal Wheels (demo)", "Delhi"),
]

# ---- demo listings (fictional) ----------------------------------------------------------------------------------
# (seller, model slug, variant name, mfg year, reg year, km, owners, city, locality, rto, colour, price INR,
#  days since published, accident disclosure, insurance note or None, service note or None, featured)
NONE_DECLARED = "No accident declared by the seller"
L = []


def add(seller, model, variant, year, km, owners, city, locality, rto, colour, price, days,
        accident=NONE_DECLARED, insurance=None, service=None, featured=False, reg_year=None, img=None):
    L.append(dict(seller=seller, model=model, variant=variant, year=year, reg_year=reg_year or year, km=km,
                  owners=owners, city=city, locality=locality, rto=rto, colour=colour, price=price, days=days,
                  accident=accident, insurance=insurance, service=service, featured=featured, img=img or model))


add("ravi", "swift", "ZXi AMT Petrol", 2019, 48000, 1, "Hyderabad", "Gachibowli", "TS09", "Pearl Arctic White", 535000, 3, insurance="Comprehensive policy, valid for about 8 more months (seller statement)", service="Serviced at authorised centre, bills available (seller statement)")
add("sana", "baleno", "Zeta Petrol MT", 2020, 36500, 1, "Bengaluru", "Indiranagar", "KA03", "Nexa Blue", 660000, 5, service="Regular servicing, service book available (seller statement)")
add("arjun", "brezza", "ZXi AT Petrol", 2022, 21000, 1, "Pune", "Kothrud", "MH12", "Splendid Silver", 1025000, 2, insurance="Comprehensive policy (seller statement)", featured=True)
add("vikram", "dzire", "VXi Petrol MT", 2018, 62000, 2, "Jaipur", "Malviya Nagar", "RJ14", "Magma Grey", 440000, 9)
add("meera", "ertiga", "VXi Petrol MT", 2019, 71000, 1, "Kochi", "Edappally", "KL07", "Pearl White", 710000, 6, service="Dealer serviced until 60,000 km (seller statement)")
add("priya", "i20", "Sportz Petrol MT", 2020, 33000, 1, "Mumbai", "Andheri West", "MH02", "Polar White", 685000, 4, featured=True)
add("d_apex", "creta", "SX Diesel MT", 2019, 69000, 1, "Hyderabad", "Kondapur", "TS07", "Sleek Silver", 1125000, 1, insurance="Comprehensive policy (dealer statement)", service="Service history available on request (dealer statement)", featured=True, img="creta-gs")
add("d_royal", "creta", "SX Petrol MT", 2021, 29000, 1, "Delhi", "Dwarka", "DL10", "Phantom Black", 1290000, 7, featured=True)
add("priya", "venue", "S Petrol MT", 2020, 41000, 2, "Chennai", "Adyar", "TN07", "Typhoon Silver", 755000, 12, accident="Minor bumper repaint declared by the seller")
add("arjun", "verna", "SX Petrol MT", 2021, 27000, 1, "Ahmedabad", "Satellite", "GJ01", "Fiery Red", 960000, 8)
add("vikram", "grand-i10-nios", "Sportz Petrol MT", 2021, 24000, 1, "Lucknow", "Gomti Nagar", "UP32", "Aqua Teal", 550000, 15)
add("d_apex", "nexon", "XZ+ Petrol MT", 2021, 32000, 1, "Hyderabad", "Madhapur", "TS09", "Daytona Grey", 915000, 2, insurance="Comprehensive policy (dealer statement)", featured=True)
add("sana", "nexon", "XZ Diesel MT", 2020, 58000, 1, "Pune", "Baner", "MH14", "Flame Red", 870000, 11)
add("meera", "punch", "Adventure Petrol MT", 2022, 14500, 1, "Chandigarh", "Sector 22", "CH01", "Tropical Mist", 675000, 5)
add("d_metro", "city", "VX Petrol MT", 2020, 38000, 1, "Mumbai", "Powai", "MH01", "Lunar Silver", 1085000, 6)
add("d_royal", "city", "ZX CVT Petrol", 2022, 18000, 1, "Delhi", "Saket", "DL03", "Platinum White Pearl", 1340000, 1, insurance="Comprehensive policy (dealer statement)", featured=True)
add("vikram", "amaze", "VX Petrol MT", 2018, 58000, 2, "Kolkata", "Salt Lake", "WB02", "Modern Steel", 560000, 18)
add("d_apex", "innova-crysta", "2.4 GX Diesel MT", 2018, 98000, 2, "Hyderabad", "Banjara Hills", "TS08", "Silver", 1575000, 4, service="Serviced regularly, records partially available (dealer statement)")
add("d_royal", "fortuner", "2.8 4x2 Diesel AT", 2019, 76000, 1, "Delhi", "Vasant Kunj", "DL01", "Attitude Black", 3350000, 2, insurance="Comprehensive policy (dealer statement)", featured=True)
add("meera", "glanza", "G Petrol MT", 2021, 22000, 1, "Kochi", "Kakkanad", "KL01", "Gaming Grey", 735000, 10)
add("sana", "seltos", "HTX Petrol MT", 2020, 46000, 1, "Bengaluru", "HSR Layout", "KA01", "Intense Red", 1110000, 7, service="Dealer serviced (seller statement)")
add("priya", "sonet", "HTK+ Petrol MT", 2021, 26500, 1, "Chennai", "Velachery", "TN22", "Aurora Black Pearl", 895000, 13)
add("ravi", "carens", "Premium Petrol MT", 2022, 19000, 1, "Hyderabad", "Kukatpally", "TS11", "Imperial Blue", 1165000, 1, featured=True)
add("d_metro", "xuv700", "AX7 Diesel AT", 2022, 31000, 1, "Pune", "Viman Nagar", "MH12", "Everest White", 2180000, 2, insurance="Comprehensive policy (dealer statement)", featured=True)
add("arjun", "thar", "LX Diesel 4x4 MT", 2021, 28000, 1, "Chandigarh", "Sector 35", "CH01", "Red Rage", 1490000, 3, featured=True)
add("vikram", "polo", "Highline Plus Petrol MT", 2018, 52000, 1, "Ahmedabad", "Prahlad Nagar", "GJ05", "Carbon Steel Grey", 580000, 20)
add("sana", "taigun", "GT Petrol AT", 2022, 20500, 1, "Bengaluru", "Koramangala", "KA05", "Curcuma Yellow", 1530000, 4, featured=True)
add("d_royal", "slavia", "Style Petrol AT", 2023, 11000, 1, "Delhi", "Rohini", "DL07", "Candy White", 1595000, 2)
add("d_apex", "kushaq", "Style Petrol MT", 2022, 23000, 1, "Hyderabad", "Jubilee Hills", "TS09", "Honey Orange", 1220000, 5)
add("d_metro", "3-series", "320d Luxury Line", 2019, 47000, 1, "Mumbai", "Bandra West", "MH02", "Mineral White", 2890000, 3, service="Serviced at BMW authorised centre, records available (dealer statement)", featured=True)
add("sana", "x1", "sDrive20d xLine", 2018, 61000, 2, "Bengaluru", "Jayanagar", "KA02", "Alpine White", 2150000, 14, accident="Minor panel repair declared by the seller")
add("d_royal", "c-class", "C 220d Prime", 2019, 52000, 1, "Delhi", "Greater Kailash", "DL04", "Obsidian Black", 3150000, 6, service="Mercedes-Benz authorised service (dealer statement)")
add("arjun", "gla", "200 Sport Petrol", 2018, 40000, 1, "Mumbai", "Juhu", "MH02", "Polar White", 2290000, 9)
add("d_apex", "a4", "35 TDI Premium Plus", 2019, 49000, 1, "Hyderabad", "Banjara Hills", "TS09", "Glacier White", 2680000, 8, insurance="Comprehensive policy (dealer statement)")
add("d_metro", "q3", "35 TDI quattro Premium Plus", 2020, 38000, 1, "Pune", "Koregaon Park", "MH12", "Navarra Blue", 3190000, 4, featured=True)

DESCRIPTIONS = {
    "HATCHBACK": "Well kept city hatchback with easy parking and low running costs. Demo listing: the description is fictional placeholder text.",
    "SEDAN": "Comfortable sedan with a spacious cabin and a smooth drive. Demo listing: the description is fictional placeholder text.",
    "SUV": "Practical SUV with good ground clearance and a commanding view of the road. Demo listing: the description is fictional placeholder text.",
    "MUV": "Roomy family vehicle with flexible seating and ample luggage space. Demo listing: the description is fictional placeholder text.",
}


# ---- demo rental partners and listings (fictional) ---------------------------------------------------------------
# key, display name, email local part, phone, business name (None = individual owner), city
PARTNERS = [
    ("p_zippy", "Zippy Drive Rentals", "zippy.drive", "+916000000021", "Zippy Drive Rentals (demo)", "Hyderabad"),
    ("p_roam", "RoamEasy Cars", "roameasy", "+916000000022", "RoamEasy Cars (demo)", "Bengaluru"),
    ("p_citygo", "CityGo Self-Drive", "citygo", "+916000000023", "CityGo Self-Drive (demo)", "Mumbai"),
    ("p_nikhil", "Nikhil Reddy", "nikhil.r", "+916000000024", None, "Pune"),
]

# partner, model, variant, year, km, city, [(pickup point, address)], colour, daily INR, hourly INR|None, deposit INR,
# km allowance per day, excess INR per km, booking mode, featured
RENTALS = [
    ("p_zippy", "swift", "ZXi AMT Petrol", 2022, 18000, "Hyderabad", [("Gachibowli Metro Station", "Gachibowli, Hyderabad"), ("Hyderabad Airport (RGIA) Parking", "Shamshabad, Hyderabad")], "Pearl White", 1500, 120, 3000, 250, 9, "INSTANT", True),
    ("p_roam", "i20", "Sportz Petrol MT", 2022, 21000, "Bengaluru", [("Indiranagar 100ft Road", "Indiranagar, Bengaluru"), ("Kempegowda Airport Car Park", "Devanahalli, Bengaluru")], "Polar White", 1700, 140, 4000, 250, 9, "INSTANT", False),
    ("p_nikhil", "brezza", "ZXi AT Petrol", 2022, 16000, "Pune", [("Koregaon Park", "North Main Road, Pune")], "Splendid Silver", 2400, 190, 6000, 300, 11, "INSTANT", True),
    ("p_citygo", "creta", "SX Petrol MT", 2022, 24000, "Mumbai", [("Andheri East Metro", "Andheri East, Mumbai"), ("Bandra Kurla Complex", "BKC, Mumbai")], "Phantom Black", 2800, 220, 8000, 300, 12, "APPROVAL", True),
    ("p_roam", "nexon", "XZ+ Petrol MT", 2022, 19000, "Delhi", [("Connaught Place", "Connaught Place, New Delhi"), ("IGI Airport T3", "Terminal 3, New Delhi")], "Daytona Grey", 2200, 180, 6000, 300, 10, "INSTANT", False),
    ("p_zippy", "seltos", "HTX Petrol MT", 2021, 33000, "Hyderabad", [("Banjara Hills Road No. 12", "Banjara Hills, Hyderabad")], "Intense Red", 2600, 210, 8000, 300, 12, "INSTANT", True),
    ("p_roam", "innova-crysta", "2.4 GX Diesel MT", 2021, 52000, "Bengaluru", [("Whitefield ITPL", "Whitefield, Bengaluru")], "Silver", 4200, None, 12000, 300, 14, "APPROVAL", False),
    ("p_citygo", "fortuner", "2.8 4x2 Diesel AT", 2021, 41000, "Delhi", [("Saket Select Citywalk", "Saket, New Delhi")], "Attitude Black", 6500, None, 25000, 300, 20, "APPROVAL", True),
    ("p_nikhil", "thar", "LX Diesel 4x4 MT", 2022, 14000, "Goa", [("Candolim Beach Road", "Candolim, North Goa"), ("Dabolim Airport", "Dabolim, South Goa")], "Napoli Black", 4800, None, 15000, 250, 16, "APPROVAL", True),
    ("p_citygo", "city", "ZX CVT Petrol", 2022, 22000, "Chennai", [("T. Nagar", "T. Nagar, Chennai")], "Platinum White Pearl", 2300, 190, 7000, 250, 11, "INSTANT", False),
    ("p_zippy", "ertiga", "VXi Petrol MT", 2021, 39000, "Kochi", [("Edappally Junction", "Edappally, Kochi"), ("Cochin Airport", "Nedumbassery, Kochi")], "Pearl White", 2400, None, 6000, 250, 11, "INSTANT", False),
    ("p_zippy", "carens", "Premium Petrol MT", 2022, 17000, "Hyderabad", [("Kukatpally Housing Board", "Kukatpally, Hyderabad")], "Imperial Blue", 2700, None, 8000, 300, 12, "INSTANT", False),
    ("p_roam", "kushaq", "Style Petrol MT", 2022, 20000, "Bengaluru", [("Koramangala 5th Block", "Koramangala, Bengaluru")], "Honey Orange", 2500, 200, 8000, 300, 12, "INSTANT", True),
    ("p_citygo", "xuv700", "AX7 Diesel AT", 2022, 26000, "Mumbai", [("Powai Hiranandani", "Powai, Mumbai")], "Everest White", 4600, None, 15000, 300, 16, "APPROVAL", False),
    ("p_nikhil", "baleno", "Zeta Petrol MT", 2021, 28000, "Pune", [("Kothrud Depot", "Kothrud, Pune")], "Nexa Blue", 1600, 130, 3500, 250, 9, "INSTANT", False),
    ("p_citygo", "dzire", "VXi Petrol MT", 2021, 31000, "Chennai", [("Adyar Signal", "Adyar, Chennai")], "Magma Grey", 1500, 120, 3000, 250, 9, "INSTANT", False),
]
