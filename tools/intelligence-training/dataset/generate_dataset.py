#!/usr/bin/env python3
"""Dataset generator for Ariadne Sense travel expense classification.

Generates realistic multi-lingual travel receipts and expense descriptions across
eight categories:
- Food
- Transport
- Accommodation
- Shopping
- Groceries
- Activities
- Health
- Other
"""

import json
import random
from pathlib import Path

ROOT = Path(__file__).resolve().parent

CATEGORIES = [
    "Food",
    "Transport",
    "Accommodation",
    "Shopping",
    "Groceries",
    "Activities",
    "Health",
    "Other",
]

# Vocabulary and templates per category
FOOD_MERCHANTS = [
    "Old Town Cafe", "Blue Bottle Coffee", "Starbucks", "Bistro de Paris",
    "Trattoria Da Mario", "Sakura Ramen", "Le Petit Croissant", "Burger King",
    "McDonald's", "Shake Shack", "Taco Bell", "Pizza Express", "Ganesh Chai Stall",
    "Night Market Noodle Bar", "Bangkok Street Food", "Golden Dragon Dim Sum",
    "El Molino Bakery", "Pasteleria San Jose", "Sushi Samba", "Kyoto Izakaya",
    "Waffle House", "Dunkin' Donuts", "Tim Hortons", "Paul Boulangerie",
    "Pret A Manger", "Nando's Peri Peri", "Osteria Francescana", "Buvette Bistro",
    "Chai Point", "Saravanaa Bhavan", "Pizzeria Napoli", "Seoul Korean BBQ",
    "Haad Rin Beach Bar", "Vienna Kaffeehaus", "Pastis NYC", "Honest Greens",
    "Fish & Chips Bar", "Creperie Bretonne", "Gelateria di Roma", "Tapas Bar Sol",
    "Curry House CoCo", "Din Tai Fung", "Pho Saigon", "Ippudo Ramen", "Hard Rock Cafe"
]

FOOD_ITEMS = [
    "cappuccino espresso latte flat white americano iced tea",
    "croissant pain au chocolat bagel avocado toast blueberry muffin",
    "margherita pizza spaghetti carbonara lasagna ravioli garlic bread",
    "cheeseburger double beef burger fries onion rings cola zero",
    "tonkotsu ramen gyoza edamame chashu pork matcha tea",
    "chicken tikka masala garlic naan biryani mango lassi butter chicken",
    "tacos al pastor carnitas quesadilla guacamole chips salsa",
    "pad thai green curry spring rolls tom yum mango sticky rice",
    "sushi combo salmon nigiri tuna roll miso soup seaweed salad",
    "fish and chips tartar sauce malt vinegar mushy peas draught beer",
    "crepe sucre nutella banana cider espresso double",
    "steak frites bernaise red wine glass chocolate mousse",
    "lunch set special dinner set menu combo table 4 cover charge tip"
]

TRANSPORT_MERCHANTS = [
    "Uber", "Grab Taxi", "Lyft", "Bolt", "FreeNow", "Ola Cabs", "Cabify",
    "SNCF TGV", "Deutsche Bahn ICE", "JR Pass East", "Renfe AVE", "Trenitalia Frecciarossa",
    "Eurostar", "Amtrak Northeast", "Lufthansa", "British Airways", "Air France",
    "Emirates Airlines", "Delta Air Lines", "United Airlines", "Singapore Airlines",
    "Heathrow Express", "Narita Express", "Airport Metro Transit", "MTA New York Subway",
    "RATP Paris Metro", "TfL Underground", "Tokyo Metro Pass", "Yellow Cab NYC",
    "Hertz Car Rental", "Avis Car Rental", "Sixt Autovermietung", "Enterprise Rent-A-Car",
    "Shell Gas Station", "BP Service Station", "TotalEnergies Fuel", "Chevron Service",
    "City Center Parking Garage", "Airport Long Term Parking", "Toll Road Express Pass",
    "Ferry Terminal Ticket Office", "Venice Vaporetto", "Bangkok Chao Phraya Express"
]

TRANSPORT_ITEMS = [
    "ride fare trip fare drop off pickup surge base fare tip distance miles km",
    "train ticket standard class second class seat reservation carriage coach",
    "flight boarding pass economy seat luggage allowance excess baggage check-in",
    "subway single pass 1-day travelcard 7-day metro card reload tap in tap out",
    "taxi receipt meter fare waiting time night surcharge airport pickup",
    "unleaded petrol diesel 95 octane pump 4 fuel litres gallons receipt",
    "car rental 3 days compact class collision damage waiver gps toll transponder",
    "parking ticket 4 hours parking validation entry 14:20 exit 18:22 lot b",
    "expressway toll barrier receipt highway pass electronic vignette",
    "ferry ticket round trip passenger bicycle deck crossing"
]

ACCOMMODATION_MERCHANTS = [
    "Marriott Hotel & Resorts", "Hilton Garden Inn", "Hyatt Regency",
    "Ibis Budget Hotel", "Mercure City Centre", "Novotel Airport",
    "Airbnb Reservation", "Booking.com BV", "Agoda International", "Hostelworld",
    "Generator Hostel Berlin", "St Christopher's Inn London", "Wombat's City Hostel Vienna",
    "Four Seasons Luxury Resort", "The Ritz-Carlton", "InterContinental Hotel",
    "Sheraton Grand", "Radisson Blu", "Best Western Plus", "Holiday Inn Express",
    "Khaosan Road Guesthouse", "Ryokan Kyoto Traditional", "Alpine Lodge Chamonix",
    "Santorini Cliffside Suites", "Capsule Hotel Tokyo", "Bed and Breakfast Napoli"
]

ACCOMMODATION_ITEMS = [
    "room charge 2 nights 1 king bed deluxe room room 304 city tax",
    "checkout invoice lodging tourist tax vat 10% daily room rate keycard deposit",
    "airbnb accommodation cleaning fee service fee occupancy taxes 4 nights",
    "hostel dorm bed 6-bed mixed dormitory locker rental linen towel fee",
    "late checkout minibar charge breakfast included resort fee wifi charge",
    "residence stay studio apartment tourist lodging registration fee",
    "ryokan traditional stay dinner breakfast futon onsen fee accommodation"
]

SHOPPING_MERCHANTS = [
    "Zara", "H&M", "Uniqlo", "Apple Store", "Mango", "Sephora", "Nike Store",
    "Adidas Flagship", "Decathlon Sports", "Massimo Dutti", "Bata Shoe Store",
    "Tokyo Hands Department", "Harrods London", "Galeries Lafayette Paris",
    "Macy's Herald Square", "Duty Free Airport Shop", "World Duty Free",
    "Souvenir Shop Old Town", "Artisan Leather Goods", "Waterstones Booksellers",
    "Fnac Electronique", "Bic Camera Tokyo", "Yodobashi Akiba", "Swatch Boutique",
    "Ray-Ban Sunglasses Store", "Lush Cosmetics", "Boutique Artisanal Florence",
    "Vintage Clothing Emporium", "City Center Mall Outlet", "Baggage Luggage World"
]

SHOPPING_ITEMS = [
    "cotton t-shirt slim jeans wool sweater winter coat jacket scarf gloves",
    "running shoes leather boots sneakers dress socks shoe polish laces",
    "leather wallet handbag travel backpack suitcase carry-on luggage strap",
    "postcards magnet keychain ceramic mug handmade souvenir tote bag",
    "usb-c cable travel adapter charging plug power bank wired earphones",
    "perfume eau de toilette lip balm skin cream moisturizer sunscreen",
    "paperback novel guidebook city map travel journal fountain pen",
    "duty free chocolate box perfume 100ml sunglasses polarized watch"
]

GROCERIES_MERCHANTS = [
    "Carrefour Express", "7-Eleven Store", "FamilyMart Convenience", "Lawson Station",
    "Tesco Express", "Sainsbury's Local", "Aldi Market", "Lidl Supermarket",
    "Monoprix Gourmet", "Trader Joe's", "Whole Foods Market", "Edeka Frischemarkt",
    "Biedronka Supermarket", "Żabka Prosto z Pieca", "Woolworths Metro",
    "Mini Mart City", "Central Food Hall", "Corner Bodega Deli", "Kroger Fresh",
    "Coop Supermercato", "Conad City", "Albert Heijn To Go", "SPAR Express"
]

GROCERIES_ITEMS = [
    "bottled mineral water 1.5l fresh orange juice sparkling soda can",
    "fresh milk 1l plain yoghurt cheddar cheese block butter pack",
    "french baguette sliced bread sourdough roll butter croissant 4pk",
    "bananas 1kg red apples green grapes lemon orange box fresh fruit",
    "potato chips salted peanuts roasted cashews chocolate bar snack",
    "instant noodles cup ramen boxed cereal oats granola bar",
    "eggs 6pk ham slices turkey breast cold cuts sandwich pack",
    "supermarket receipt total items 8 subtotal card paid cash change"
]

ACTIVITIES_MERCHANTS = [
    "Musée du Louvre Paris", "The British Museum", "Metropolitan Museum of Art",
    "Rijksmuseum Amsterdam", "Uffizi Gallery Florence", "Vatican Museums",
    "Prado National Museum", "City Walking Tours Ltd", "Hop-On Hop-Off City Sightseeing",
    "Eiffel Tower Observatory", "Empire State Building Deck", "Tokyo Skytree",
    "Disneyland Resort Tickets", "Universal Studios Theme Park", "London Eye Observation",
    "Colosseum Archaeological Park", "Alhambra Palace Granada", "Sagrada Familia Basilica",
    "Grand Canyon National Park", "Kyoto Temple Admission", "Ski Pass Alpine Resort",
    "Catamaran Boat Tour", "Symphony Orchestra Concert Hall", "West End Musical Theatre",
    "Cineworld Cinema", "City Aquarium & Zoo", "Planetarium Science Center"
]

ACTIVITIES_ITEMS = [
    "general admission adult ticket standard entry timeslot 10:30am",
    "museum entrance exhibition pass audio guide rental student discount",
    "guided walking tour 2 hours historical old town English guide voucher",
    "observation deck fast track express elevator summit level view",
    "theme park 1-day passport adult child ride access admission",
    "theatre evening performance stall seat row g program book ticket",
    "national park visitor permit vehicle pass trail access camping permit",
    "boat cruise 60 minutes river tour sightseeing recorded commentary ticket"
]

HEALTH_MERCHANTS = [
    "Boots Pharmacy", "CVS Pharmacy", "Walgreens Drugstore", "Pharmacie Centrale",
    "Apotheke am Markt", "Farmacia San Marco", "Matsumoto Kiyoshi Drug",
    "Guardian Pharmacy", "Watsons Personal Care", "Shoppers Drug Mart",
    "City Medical Travel Clinic", "International Dental Center", "Airport First Aid Post",
    "Emergency Walk-in Clinic", "Dr Martin General Practitioner", "PharmaCare Express"
]

HEALTH_ITEMS = [
    "ibuprofen tablets paracetamol headache pain relief aspirin 500mg",
    "adhesive band-aids sterile gauze disinfectant antiseptic spray pads",
    "sunscreen spf 50 lotion after sun aloe vera gel insect repellent spray",
    "antihistamine allergy tablets motion sickness travel pills ginger chews",
    "throat lozenges cough drops vitamin c effervescent hydration salts",
    "eye drops lubricating saline solution contact lens case travel size",
    "medical consultation prescription fee doctor visit receipt walk-in clinic",
    "dental checkup temporary filling toothache relief dental floss"
]

OTHER_MERCHANTS = [
    "Currency Exchange Global FX", "Travelex Airport Exchange", "Western Union Money",
    "Sim Card Kiosk Airport", "Vodafone Telecom Store", "Orange Mobile Boutique",
    "Laundromat Coin Wash", "Speed Queen Laundry Service", "Dry Cleaning Express",
    "Left Luggage Station", "Luggage Storage City Center", "Post Office Branch",
    "DHL Express Delivery", "FedEx Office Print & Ship", "City Hall Administrative Office",
    "Embassy Visa Processing", "Public Restroom Attendant", "ATM Cash Withdrawal Fee"
]

OTHER_ITEMS = [
    "currency exchange commission foreign exchange rate spread receipt",
    "tourist esim prepaid data package 10gb sim card registration activation",
    "laundry self service wash 8kg tumble dry detergent powder softener coin",
    "luggage storage 2 bags 24 hours cloakroom locker claim ticket",
    "postage stamps international airmail postcard shipping envelope box",
    "photocopy printing documents passport photos scan service printout",
    "service fee administrative charge consular fee document legalization",
    "atm operator surcharge transaction fee cash dispensation receipt"
]

CATEGORY_DATA = {
    "Food": (FOOD_MERCHANTS, FOOD_ITEMS),
    "Transport": (TRANSPORT_MERCHANTS, TRANSPORT_ITEMS),
    "Accommodation": (ACCOMMODATION_MERCHANTS, ACCOMMODATION_ITEMS),
    "Shopping": (SHOPPING_MERCHANTS, SHOPPING_ITEMS),
    "Groceries": (GROCERIES_MERCHANTS, GROCERIES_ITEMS),
    "Activities": (ACTIVITIES_MERCHANTS, ACTIVITIES_ITEMS),
    "Health": (HEALTH_MERCHANTS, HEALTH_ITEMS),
    "Other": (OTHER_MERCHANTS, OTHER_ITEMS),
}


def make_receipt(category: str, merchant: str, item_line: str, rng: random.Random) -> str:
    """Generate a realistic receipt string given merchant and items."""
    amount_int = rng.randint(2, 250)
    amount_dec = rng.randint(0, 99)
    currency = rng.choice(["EUR", "USD", "GBP", "PLN", "JPY", "INR", "THB", "SGD", "$", "€", "£"])
    date_day = rng.randint(1, 28)
    date_month = rng.randint(1, 12)
    date_year = 2026
    hour = rng.randint(8, 22)
    minute = rng.randint(0, 59)
    date_str = f"{date_year}-{date_month:02d}-{date_day:02d} {hour:02d}:{minute:02d}"

    lines = [
        merchant,
        f"Date: {date_str}",
        f"Receipt #{rng.randint(10000, 99999)}",
        "--------------------------------",
    ]

    words = item_line.split()
    sample_size = rng.randint(2, min(5, len(words)))
    chosen_words = rng.sample(words, sample_size)
    for w in chosen_words:
        price = rng.uniform(1.5, 45.0)
        lines.append(f"{w.capitalize()}   {price:.2f}")

    lines.append("--------------------------------")
    lines.append(f"Subtotal: {amount_int}.{amount_dec:02d}")
    vat = round(amount_int * 0.1, 2)
    lines.append(f"VAT / Tax: {vat:.2f}")
    lines.append(f"TOTAL: {currency} {amount_int + vat:.2f}")
    payment = rng.choice(["VISA", "MASTERCARD", "APPLE PAY", "CASH", "CONTACTLESS"])
    lines.append(f"Payment Method: {payment}")
    lines.append(f"Auth: {rng.randint(100000, 999999)} THANK YOU!")

    return "\n".join(lines)


def generate_dataset(examples_per_category: int = 750, seed: int = 42):
    rng = random.Random(seed)
    records = []

    for category in CATEGORIES:
        merchants, item_lists = CATEGORY_DATA[category]
        for _ in range(examples_per_category):
            merchant = rng.choice(merchants)
            item_line = rng.choice(item_lists)
            style = rng.random()
            if style < 0.65:
                # Full receipt text
                text = make_receipt(category, merchant, item_line, rng)
            elif style < 0.85:
                # Short receipt or description (e.g. merchant + items)
                text = f"{merchant}\n{item_line}\nTotal: {rng.randint(5, 120)}.00"
            else:
                # Merchant name only or transaction line
                text = f"{merchant} - {item_line.split()[0]}"

            records.append({
                "text": text,
                "merchant": merchant,
                "category": category,
            })

    rng.shuffle(records)
    return records


def main():
    print("Generating Ariadne Sense travel expense dataset...")
    records = generate_dataset(examples_per_category=750, seed=42)
    total = len(records)
    print(f"Generated {total} examples across {len(CATEGORIES)} categories.")

    split_idx = int(total * 0.8)
    train_data = records[:split_idx]
    val_data = records[split_idx:]

    train_path = ROOT / "train.jsonl"
    val_path = ROOT / "val.jsonl"

    with open(train_path, "w", encoding="utf-8") as f:
        for r in train_data:
            f.write(json.dumps(r) + "\n")

    with open(val_path, "w", encoding="utf-8") as f:
        for r in val_data:
            f.write(json.dumps(r) + "\n")

    print(f"Wrote {len(train_data)} train examples to {train_path.name}")
    print(f"Wrote {len(val_data)} validation examples to {val_path.name}")


if __name__ == "__main__":
    main()
