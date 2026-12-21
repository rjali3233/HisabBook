package com.hisabbook.app.ui.products

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hisabbook.app.data.db.CategoryDao
import com.hisabbook.app.data.db.CategoryResult
import com.hisabbook.app.data.db.CategoryWithCount
import com.hisabbook.app.domain.ProductValidation
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class CategoriesViewModel @Inject constructor(private val dao: CategoryDao) : ViewModel() {

    /** Null while loading. */
    val categories: StateFlow<List<CategoryWithCount>?> = dao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    suspend fun add(name: String): CategoryResult {
        if (!ProductValidation.isValidCategoryName(name)) return CategoryResult.Invalid
        return if (dao.insert(ProductValidation.cleanName(name), System.currentTimeMillis()) != null) {
            CategoryResult.Ok
        } else {
            CategoryResult.Duplicate
        }
    }

    suspend fun rename(id: Long, name: String): CategoryResult {
        if (!ProductValidation.isValidCategoryName(name)) return CategoryResult.Invalid
        return if (dao.rename(id, ProductValidation.cleanName(name))) CategoryResult.Ok else CategoryResult.Duplicate
    }

    suspend fun delete(id: Long): CategoryResult = dao.delete(id)
}
