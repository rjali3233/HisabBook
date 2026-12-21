"""
HisabBook icon family - single source of truth.

24x24 grid, 1.75 stroke, round caps and joins. Each icon is a list of path ops:
  ("s", d)   stroke only
  ("f", d)   fill only (non-zero)
  ("e", d)   fill only, even-odd (cut-outs)
  ("fs", d)  fill + thin same-colour stroke (rounds the corners of filled shapes)
  ("fe", d)  even-odd fill + thin stroke

`gen_icons.py` turns this into app/src/main/java/.../ui/icons/HisabIcons.kt and a preview sheet, so the
Kotlin icons are exactly what was inspected. All shapes are original geometry drawn for this project.
"""

# Doc outline reused by several icons.
DOC = "M7 3h7l5 5v11a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z M14 3v5h5"
CARD = "M5 6h14a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2z"
CIRCLE = "M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18z"
RECEIPT = ("M6.5 3h11A1.5 1.5 0 0 1 19 4.5V21l-2.5-1.5L14 21l-2-1.5L10 21l-2.5-1.5L5 21V4.5A1.5 1.5 0 0 1 6.5 3z")

# name -> (auto_mirror, [ops])
ICONS = {
    # ---- bottom navigation: line + filled pairs -------------------------------------------------
    "Home": (False, [("s", "M3.5 11 12 4l8.5 7 M5.5 9.7V19a1.5 1.5 0 0 0 1.5 1.5h3v-5h4v5h3a1.5 1.5 0 0 0 1.5-1.5V9.7")]),
    "HomeFilled": (False, [
        ("s", "M3.5 11 12 4l8.5 7"),
        ("fs", "M5.5 10.2 12 4.9l6.5 5.3V19a1.5 1.5 0 0 1-1.5 1.5h-3v-5h-4v5H7A1.5 1.5 0 0 1 5.5 19z"),
    ]),
    "Customers": (False, [("s", "M9.5 12a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7z M3 19.5c.5-3.3 3.1-5.2 6.5-5.2s6 1.9 6.5 5.2 "
                              "M15.7 5.3a3.5 3.5 0 0 1 0 6.6 M18.3 14.6c1.5.8 2.4 2.2 2.7 4.4")]),
    "CustomersFilled": (False, [
        ("fs", "M9.5 12a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7z"),
        ("fs", "M2.9 19.2c.5-3 3-4.9 6.6-4.9s6.1 1.9 6.6 4.9a.7.7 0 0 1-.7.8H3.6a.7.7 0 0 1-.7-.8z"),
        ("s", "M15.7 5.3a3.5 3.5 0 0 1 0 6.6 M18.3 14.6c1.5.8 2.4 2.2 2.7 4.4"),
    ]),
    "Products": (False, [("s", "M12 3.2 4.2 7v10L12 20.8 19.8 17V7z M4.2 7 12 10.8 19.8 7 M12 10.8v10")]),
    "ProductsFilled": (False, [
        ("fs", "M12 3.6 18.9 6.9 12 10.2 5.1 6.9z"),
        ("fs", "M4.7 8.5 11.1 11.6V19.7L4.7 16.6z"),
        ("fs", "M19.3 8.5 12.9 11.6V19.7L19.3 16.6z"),
    ]),
    "Billing": (False, [("s", RECEIPT + " M8.5 8h7 M8.5 12h7 M8.5 16h4")]),
    "BillingFilled": (False, [
        ("fe", RECEIPT + " M8.4 7h7.2v2.4H8.4z M8.4 11h7.2v2.4H8.4z M8.4 15h4.2v2.4H8.4z"),
    ]),
    "Reports": (False, [("s", "M5.5 12h3v8h-3z M10.5 4.5h3V20h-3z M15.5 8.5h3V20h-3z")]),
    "ReportsFilled": (False, [
        ("fs", "M5.5 12h3v8h-3z"), ("fs", "M10.5 4.5h3V20h-3z"), ("fs", "M15.5 8.5h3V20h-3z"),
    ]),

    # ---- actions ---------------------------------------------------------------------------------
    "Add": (False, [("s", "M12 5v14 M5 12h14")]),
    "Undo": (True, [("s", "M8 5 4 9l4 4 M4 9h10a6 6 0 1 1 0 12H8")]),
    "Minus": (False, [("s", "M5 12h14")]),
    "Edit": (False, [("s", "M4.5 19.5l1-4.2L16.6 4.2a2 2 0 0 1 2.8 0l.4.4a2 2 0 0 1 0 2.8L8.7 18.5z M14.5 6.3l3.2 3.2")]),
    "Delete": (False, [("s", "M5 7h14 M10 7V5.5A1.5 1.5 0 0 1 11.5 4h1A1.5 1.5 0 0 1 14 5.5V7 "
                             "M6.5 7l.8 11.2A1.8 1.8 0 0 0 9.1 20h5.8a1.8 1.8 0 0 0 1.8-1.8L17.5 7 M10.2 11v5 M13.8 11v5")]),
    "Archive": (False, [("s", "M4.2 5h15.6a.7.7 0 0 1 .7.7v2.6a.7.7 0 0 1-.7.7H4.2a.7.7 0 0 1-.7-.7V5.7a.7.7 0 0 1 .7-.7z "
                              "M5.5 9v9A1.5 1.5 0 0 0 7 19.5h10a1.5 1.5 0 0 0 1.5-1.5V9 M10 13h4")]),
    "Search": (False, [("s", "M10.5 17a6.5 6.5 0 1 0 0-13 6.5 6.5 0 0 0 0 13z M15.3 15.3 20 20")]),
    "Filter": (False, [("s", "M4 5.5h16l-6 7.2V18l-4 2v-7.3z")]),
    "Sort": (False, [("s", "M7 5v14 M7 19l-3-3 M7 19l3-3 M17 19V5 M17 5l-3 3 M17 5l3 3")]),
    "Calendar": (False, [("s", "M6.5 5h11A2.5 2.5 0 0 1 20 7.5v10a2.5 2.5 0 0 1-2.5 2.5h-11A2.5 2.5 0 0 1 4 17.5v-10A2.5 2.5 0 0 1 6.5 5z "
                               "M4 10h16 M8.5 3v4 M15.5 3v4")]),
    "DatePicker": (False, [("s", "M6.5 5h11A2.5 2.5 0 0 1 20 7.5v10a2.5 2.5 0 0 1-2.5 2.5h-11A2.5 2.5 0 0 1 4 17.5v-10A2.5 2.5 0 0 1 6.5 5z "
                                 "M4 10h16 M8.5 3v4 M15.5 3v4 M9.2 15l2 2 3.8-3.8")]),
    # Back / Forward carry autoMirror = true: Compose flips them in RTL, so Back always points to "previous".
    "Back": (True, [("s", "M19 12H5 M11 6l-6 6 6 6")]),
    "Forward": (True, [("s", "M5 12h14 M13 6l6 6-6 6")]),
    "ChevronDown": (False, [("s", "M6 9.5l6 6 6-6")]),
    "ChevronForward": (True, [("s", "M9.5 6l6 6-6 6")]),
    "Close": (False, [("s", "M6 6l12 12 M18 6 6 18")]),
    "Check": (False, [("s", "M5 12.5l4.5 4.5L19 7.5")]),
    "Share": (False, [("s", "M18 8a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5z M6 14.5a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5z "
                            "M18 21a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5z M8.2 10.8l7.6-4.1 M8.2 13.2l7.6 4.1")]),
    "Pdf": (False, [("s", DOC + " M9 17.5v-5h2.2a1.6 1.6 0 0 1 0 3.2H9")]),
    "Csv": (False, [("s", DOC + " M8.5 13h7 M8.5 16.5h7 M12 11.5v7")]),
    "Download": (False, [("s", "M12 4v11 M7 11l5 5 5-5 M5 20h14")]),
    "Print": (False, [("s", "M7 8V4h10v4 M7 17H5.5A1.5 1.5 0 0 1 4 15.5v-6A1.5 1.5 0 0 1 5.5 8h13A1.5 1.5 0 0 1 20 9.5v6a1.5 1.5 0 0 1-1.5 1.5H17 M7 14h10v6H7z")]),
    "Settings": (False, [("s", "M4 7h8 M18 7h2 M4 17h2 M12 17h8 M15 9a2 2 0 1 0 0-4 2 2 0 0 0 0 4z M9 19a2 2 0 1 0 0-4 2 2 0 0 0 0 4z")]),
    "Language": (False, [("s", CIRCLE + " M3 12h18 M12 3c2.5 2.5 3.8 5.5 3.8 9s-1.3 6.5-3.8 9c-2.5-2.5-3.8-5.5-3.8-9S9.5 5.5 12 3z")]),
    "Theme": (False, [("s", CIRCLE), ("f", "M12 3a9 9 0 0 1 0 18z")]),
    "More": (False, [("f", "M12 7.2a1.7 1.7 0 1 0 0-3.4 1.7 1.7 0 0 0 0 3.4z M12 13.7a1.7 1.7 0 1 0 0-3.4 1.7 1.7 0 0 0 0 3.4z "
                           "M12 20.2a1.7 1.7 0 1 0 0-3.4 1.7 1.7 0 0 0 0 3.4z")]),

    # ---- domain ----------------------------------------------------------------------------------
    "Customer": (False, [("s", "M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8z M4.5 20c.6-3.6 3.8-6 7.5-6s6.9 2.4 7.5 6")]),
    "Product": (False, [("s", "M12 3.2 4.2 7v10L12 20.8 19.8 17V7z M4.2 7 12 10.8 19.8 7 M12 10.8v10")]),
    "Invoice": (False, [("s", DOC + " M9 12.5h6 M9 16h4")]),
    "Payment": (False, [("s", CARD + " M3 10h18 M7 14.5h3")]),
    "Cash": (False, [("s", "M4.5 7h15A1.5 1.5 0 0 1 21 8.5v7a1.5 1.5 0 0 1-1.5 1.5h-15A1.5 1.5 0 0 1 3 15.5v-7A1.5 1.5 0 0 1 4.5 7z "
                           "M12 14.5a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5z M6.5 12h.01 M17.5 12h.01")]),
    "Udhaar": (False, [("s", CIRCLE + " M9 15l6-6 M10 9h5v5")]),
    "Expense": (False, [("s", "M4 7l6 6 3.5-3.5L20 16 M14.5 16H20v-5.5")]),
    "Profit": (False, [("s", "M4 17l6-6 3.5 3.5L20 8 M14.5 8H20v5.5")]),
    "Analytics": (False, [("s", "M10.5 4.2A8.5 8.5 0 1 0 19.8 13.5H10.5z M13.5 3.2A8.5 8.5 0 0 1 20.8 10.5H13.5z")]),
    "Inventory": (False, [("s", "M12 3.5 3.5 8 12 12.5 20.5 8z M3.5 12 12 16.5 20.5 12 M3.5 16 12 20.5 20.5 16")]),
    "Stock": (False, [("s", "M9.5 3h5a1 1 0 0 1 1 1v1.5a1 1 0 0 1-1 1h-5a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1z "
                            "M8.5 5H7a2 2 0 0 0-2 2v12a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V7a2 2 0 0 0-2-2h-1.5 M9 12h6 M9 16h4")]),

    # ---- status ----------------------------------------------------------------------------------
    "Warning": (False, [("s", "M10.3 4.5 2.9 17.5A2 2 0 0 0 4.6 20.5h14.8a2 2 0 0 0 1.7-3L13.7 4.5a2 2 0 0 0-3.4 0z M12 9.5v4 M12 17h.01")]),
    "Success": (False, [("s", CIRCLE + " M8 12.5l3 3 5-6")]),
    "Error": (False, [("s", CIRCLE + " M9.2 9.2l5.6 5.6 M14.8 9.2l-5.6 5.6")]),
    "Info": (False, [("s", CIRCLE + " M12 11v5 M12 7.8h.01")]),
}

# Launcher mark, 108x108 adaptive viewport (safe zone = centre 66x66). Original geometry:
# an "H" whose crossbar is a ledger line, with a burnt-orange ledger tick forming the "B" bowl hint.
LAUNCHER_BG = "#19110E"
LAUNCHER_ACCENT = "#F07832"
LAUNCHER_ACCENT_2 = "#FF9B50"
LAUNCHER_FG = "#F5EEE8"
