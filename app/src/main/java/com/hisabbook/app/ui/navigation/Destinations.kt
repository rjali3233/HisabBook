package com.hisabbook.app.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import com.hisabbook.app.R
import com.hisabbook.app.ui.icons.HisabIcons

/**
 * The five main destinations. [icon] is the line icon shown when inactive, [iconFilled] the filled icon shown when
 * the destination is selected. [NewBill] is the raised centre disc and is never "selected", so it has no filled pair.
 */
enum class MainDestination(
    val route: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector,
    val iconFilled: ImageVector,
    val stage: Int
) {
    Home("home", R.string.nav_home, HisabIcons.Home, HisabIcons.HomeFilled, 10),
    Customers("customers", R.string.nav_customers, HisabIcons.Customers, HisabIcons.CustomersFilled, 3),
    NewBill("new_bill", R.string.nav_new_bill, HisabIcons.Billing, HisabIcons.BillingFilled, 6),
    Products("products", R.string.nav_products, HisabIcons.Products, HisabIcons.ProductsFilled, 4),
    Reports("reports", R.string.nav_reports, HisabIcons.Reports, HisabIcons.ReportsFilled, 10)
}
