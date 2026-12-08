package by.shimakser.moneygrid.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import by.shimakser.moneygrid.data.model.CategoryType

@Entity(
    tableName = "categories",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["parentId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("parentId")],
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: CategoryType,
    /** Null for a top-level category; otherwise the parent category id. */
    val parentId: Long? = null,
    val iconKey: String = "tag",
    val colorHex: String = "#607D8B",
    val sortOrder: Int = 0,
    val archived: Boolean = false,
    /** Currency of amounts entered for this category. The account may use another. */
    val currency: String = "BYN",
)
