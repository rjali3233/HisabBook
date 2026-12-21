package com.hisabbook.app.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.hisabbook.app.ui.billing.BillDetailScreen
import com.hisabbook.app.ui.billing.CustomerBillsScreen
import com.hisabbook.app.ui.billing.NewBillScreen
import com.hisabbook.app.ui.components.CustomBottomNavigation
import com.hisabbook.app.ui.customers.CustomerFormScreen
import com.hisabbook.app.ui.customers.CustomerProfileScreen
import com.hisabbook.app.ui.customers.CustomersScreen
import com.hisabbook.app.ui.customers.HistoricalEntryScreen
import com.hisabbook.app.ui.customers.ReceivePaymentScreen
import com.hisabbook.app.ui.customers.StatementScreen
import com.hisabbook.app.ui.docs.DocumentPreviewScreen
import com.hisabbook.app.ui.inventory.InventoryScreen
import com.hisabbook.app.ui.inventory.StockFormScreen
import com.hisabbook.app.ui.inventory.StockMovementsScreen
import com.hisabbook.app.ui.products.CategoriesScreen
import com.hisabbook.app.ui.products.ProductDetailScreen
import com.hisabbook.app.ui.products.ProductFormScreen
import com.hisabbook.app.ui.products.ProductsScreen
import com.hisabbook.app.ui.home.HomeActions
import com.hisabbook.app.ui.expenses.ExpensesScreen
import com.hisabbook.app.ui.home.HomeScreen
import com.hisabbook.app.ui.reports.ReportsActions
import com.hisabbook.app.ui.reports.ReportsScreen
import com.hisabbook.app.ui.settings.SettingsScreen
import com.hisabbook.app.ui.reports.TransactionsScreen
import com.hisabbook.app.ui.theme.HisabTheme

private const val ROUTE_CUSTOMER_PROFILE = "customer/{id}"
private const val ROUTE_CUSTOMER_STATEMENT = "customer/{id}/statement"
private const val ROUTE_CUSTOMER_BILLS = "customer/{id}/bills"
private const val ROUTE_CUSTOMER_PAYMENT = "customer/{id}/payment"
private const val ROUTE_CUSTOMER_HISTORICAL = "customer/{id}/historical/{kind}"
private const val ROUTE_SALE_DETAIL = "sale/{id}"
private const val ROUTE_CUSTOMER_FORM = "customer_form?id={id}"
private const val ROUTE_PRODUCT_DETAIL = "product/{id}"
private const val ROUTE_PRODUCT_FORM = "product_form?id={id}"
private const val ROUTE_PRODUCT_CATEGORIES = "product_categories"
private const val ROUTE_INVENTORY = "inventory"
private const val ROUTE_STOCK_HISTORY = "stock/{id}"
private const val ROUTE_STOCK_FORM = "stock_form/{id}/{type}"
private const val ROUTE_BILL_FOR_CUSTOMER = "bill/new?customerId={customerId}&mode={mode}"
private const val ROUTE_TRANSACTIONS = "transactions"
private const val ROUTE_EXPENSES = "expenses"
private const val ROUTE_SETTINGS = "settings"
private const val ROUTE_DOCUMENT = "doc/{kind}/{id}?preset={preset}&from={from}&to={to}"

@Composable
fun HisabBookRoot() {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    // Customer and product sub-screens keep their own tab highlighted.
    val selectedRoute = when {
        currentRoute?.startsWith("customer") == true -> MainDestination.Customers.route
        currentRoute?.startsWith("sale/") == true -> MainDestination.Customers.route
        currentRoute?.startsWith("doc/report") == true -> MainDestination.Reports.route
        currentRoute?.startsWith("doc/") == true -> MainDestination.Customers.route
        currentRoute?.startsWith("product") == true -> MainDestination.Products.route
        currentRoute == ROUTE_INVENTORY || currentRoute?.startsWith("stock") == true -> MainDestination.Products.route
        currentRoute?.startsWith("bill/") == true -> MainDestination.NewBill.route
        currentRoute == ROUTE_TRANSACTIONS || currentRoute == ROUTE_EXPENSES || currentRoute == ROUTE_SETTINGS -> MainDestination.Home.route
        else -> currentRoute
    }

    // Full-screen forms hide the bar so the keyboard and the Save/Cancel buttons have the whole screen.
    val showBottomBar = currentRoute?.let { r ->
        !(r.startsWith("doc/") || r.startsWith("customer_form") || r.startsWith("product_form") || r.startsWith("stock_form") || r.endsWith("/payment") || r.contains("/historical/") ||
            r == ROUTE_PRODUCT_CATEGORIES || r == ROUTE_SETTINGS)
    } ?: true

    fun openTab(dest: MainDestination) {
        navController.navigate(dest.route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        containerColor = HisabTheme.colors.background,
        bottomBar = {
            if (showBottomBar) CustomBottomNavigation(
                selectedRoute = selectedRoute,
                onSelect = { dest -> openTab(dest) }
            )
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = MainDestination.Home.route,
            modifier = Modifier.padding(padding)
        ) {
            composable(MainDestination.Home.route) {
                HomeScreen(
                    HomeActions(
                        onNewUdhaar = { navController.navigate("bill/new?customerId=-1&mode=credit") },
                        onNewCashSale = { navController.navigate("bill/new?customerId=-1&mode=cash") },
                        onReceivePayment = { id -> navController.navigate("customer/$id/payment") },
                        onAddCustomer = { navController.navigate("customer_form") },
                        onAddProduct = { navController.navigate("product_form") },
                        onOpenCustomers = { openTab(MainDestination.Customers) },
                        onOpenCustomer = { id -> navController.navigate("customer/$id") },
                        onOpenTransactions = { navController.navigate(ROUTE_TRANSACTIONS) },
                        onOpenSale = { id -> navController.navigate("sale/$id") },
                        onOpenStock = { id -> navController.navigate("stock/$id") },
                        onOpenInventory = { navController.navigate(ROUTE_INVENTORY) },
                        onOpenExpenses = { navController.navigate(ROUTE_EXPENSES) },
                        onOpenSettings = { navController.navigate(ROUTE_SETTINGS) }
                    )
                )
            }
            composable(MainDestination.Reports.route) {
                ReportsScreen(
                    ReportsActions(
                        onOpenCustomer = { id -> navController.navigate("customer/$id") },
                        onOpenStatement = { id -> navController.navigate("customer/$id/statement") },
                        onOpenStock = { id -> navController.navigate("stock/$id") },
                        onOpenExpenses = { navController.navigate(ROUTE_EXPENSES) },
                        onExportPdf = { sel ->
                            val custom = sel.custom
                            navController.navigate(
                                "doc/report/0?preset=${sel.preset.name}&from=${custom?.fromMillis ?: -1L}&to=${custom?.toExclusiveMillis ?: -1L}"
                            )
                        }
                    )
                )
            }
            composable(ROUTE_SETTINGS) {
                SettingsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenCategories = { navController.navigate(ROUTE_PRODUCT_CATEGORIES) }
                )
            }
            composable(ROUTE_EXPENSES) {
                ExpensesScreen(onBack = { navController.popBackStack() })
            }
            composable(ROUTE_TRANSACTIONS) {
                TransactionsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenSale = { id -> navController.navigate("sale/$id") },
                    onOpenCustomer = { id -> navController.navigate("customer/$id") }
                )
            }

            composable(MainDestination.NewBill.route) { NewBillScreen() }
            composable(
                ROUTE_BILL_FOR_CUSTOMER,
                arguments = listOf(
                    navArgument("customerId") { type = NavType.LongType; defaultValue = -1L },
                    navArgument("mode") { type = NavType.StringType; defaultValue = "" }
                )
            ) { NewBillScreen() }

            composable(MainDestination.Customers.route) {
                CustomersScreen(
                    onAddCustomer = { navController.navigate("customer_form") },
                    onOpenCustomer = { id -> navController.navigate("customer/$id") },
                    onEditCustomer = { id -> navController.navigate("customer_form?id=$id") }
                )
            }
            composable(
                ROUTE_CUSTOMER_PROFILE,
                arguments = listOf(navArgument("id") { type = NavType.LongType })
            ) {
                CustomerProfileScreen(
                    onBack = { navController.popBackStack() },
                    onEdit = { id -> navController.navigate("customer_form?id=$id") },
                    onNewUdhaar = { id -> navController.navigate("bill/new?customerId=$id") },
                    onReceivePayment = { id -> navController.navigate("customer/$id/payment") },
                    onAddPreviousUdhaar = { id -> navController.navigate("customer/$id/historical/previous") },
                    onAddOpeningBalance = { id -> navController.navigate("customer/$id/historical/opening") },
                    onStatement = { id -> navController.navigate("customer/$id/statement") },
                    onBills = { id -> navController.navigate("customer/$id/bills") },
                    onOpenBill = { saleId -> navController.navigate("sale/$saleId") },
                    onPaymentReceipt = { entryId -> navController.navigate("doc/payment/$entryId") }
                )
            }
            composable(
                ROUTE_CUSTOMER_PAYMENT,
                arguments = listOf(navArgument("id") { type = NavType.LongType })
            ) {
                ReceivePaymentScreen(onDone = { navController.popBackStack() })
            }
            composable(
                ROUTE_CUSTOMER_HISTORICAL,
                arguments = listOf(
                    navArgument("id") { type = NavType.LongType },
                    navArgument("kind") { type = NavType.StringType }
                )
            ) {
                HistoricalEntryScreen(onDone = { navController.popBackStack() })
            }
            composable(
                ROUTE_CUSTOMER_STATEMENT,
                arguments = listOf(navArgument("id") { type = NavType.LongType })
            ) {
                StatementScreen(
                    onBack = { navController.popBackStack() },
                    onOpenBill = { saleId -> navController.navigate("sale/$saleId") },
                    onPdf = { sel ->
                        val id = backStack?.arguments?.getLong("id") ?: -1L
                        val custom = sel.custom
                        navController.navigate(
                            "doc/statement/$id?preset=${sel.preset.name}&from=${custom?.fromMillis ?: -1L}&to=${custom?.toExclusiveMillis ?: -1L}"
                        )
                    }
                )
            }
            composable(
                ROUTE_CUSTOMER_BILLS,
                arguments = listOf(navArgument("id") { type = NavType.LongType })
            ) {
                CustomerBillsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenBill = { saleId -> navController.navigate("sale/$saleId") }
                )
            }
            composable(
                ROUTE_SALE_DETAIL,
                arguments = listOf(navArgument("id") { type = NavType.LongType })
            ) {
                BillDetailScreen(
                    onBack = { navController.popBackStack() },
                    onReceipt = { saleId -> navController.navigate("doc/sale/$saleId") }
                )
            }
            composable(
                ROUTE_DOCUMENT,
                arguments = listOf(
                    navArgument("kind") { type = NavType.StringType },
                    navArgument("id") { type = NavType.LongType },
                    navArgument("preset") { type = NavType.StringType; defaultValue = "ThisMonth" },
                    navArgument("from") { type = NavType.LongType; defaultValue = -1L },
                    navArgument("to") { type = NavType.LongType; defaultValue = -1L }
                )
            ) {
                DocumentPreviewScreen(onBack = { navController.popBackStack() })
            }
            composable(
                ROUTE_CUSTOMER_FORM,
                arguments = listOf(navArgument("id") { type = NavType.LongType; defaultValue = -1L })
            ) {
                CustomerFormScreen(onDone = { navController.popBackStack() })
            }

            composable(MainDestination.Products.route) {
                ProductsScreen(
                    onAddProduct = { navController.navigate("product_form") },
                    onOpenProduct = { id -> navController.navigate("product/$id") },
                    onOpenCategories = { navController.navigate(ROUTE_PRODUCT_CATEGORIES) },
                    onOpenInventory = { navController.navigate(ROUTE_INVENTORY) },
                    onEditProduct = { id -> navController.navigate("product_form?id=$id") }
                )
            }
            composable(
                ROUTE_PRODUCT_DETAIL,
                arguments = listOf(navArgument("id") { type = NavType.LongType })
            ) {
                ProductDetailScreen(
                    onBack = { navController.popBackStack() },
                    onEdit = { id -> navController.navigate("product_form?id=$id") },
                    onStock = { id -> navController.navigate("stock/$id") }
                )
            }
            composable(
                ROUTE_PRODUCT_FORM,
                arguments = listOf(navArgument("id") { type = NavType.LongType; defaultValue = -1L })
            ) {
                ProductFormScreen(onDone = { navController.popBackStack() })
            }
            composable(ROUTE_INVENTORY) {
                InventoryScreen(
                    onBack = { navController.popBackStack() },
                    onOpenProduct = { id -> navController.navigate("stock/$id") }
                )
            }
            composable(
                ROUTE_STOCK_HISTORY,
                arguments = listOf(navArgument("id") { type = NavType.LongType })
            ) {
                StockMovementsScreen(
                    onBack = { navController.popBackStack() },
                    onStockForm = { id, type -> navController.navigate("stock_form/$id/${type.name}") },
                    onOpenBill = { saleId -> navController.navigate("sale/$saleId") }
                )
            }
            composable(
                ROUTE_STOCK_FORM,
                arguments = listOf(
                    navArgument("id") { type = NavType.LongType },
                    navArgument("type") { type = NavType.StringType }
                )
            ) {
                StockFormScreen(onDone = { navController.popBackStack() })
            }
            composable(ROUTE_PRODUCT_CATEGORIES) {
                CategoriesScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}
