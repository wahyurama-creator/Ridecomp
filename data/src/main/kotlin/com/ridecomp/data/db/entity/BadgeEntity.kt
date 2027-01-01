package com.ridecomp.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.ridecomp.data.db.DbNames

/**
 * A badge the rider has (v21, T39.2). [id] is a `BadgeGroup` id. No foreign key: a badge that the other rides
 * still earn stays when its ride is deleted. [title] and [image] are for event badges only, whose picture must
 * outlive the event on the website.
 */
@Entity(tableName = DbNames.TABLE_BADGES)
class BadgeEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "earned_at") val earnedAt: Long,
    @ColumnInfo(name = "activity_id") val activityId: Long?,
    @ColumnInfo(name = "opened_at") val openedAt: Long?,
    @ColumnInfo(name = "title") val title: String? = null,
    @ColumnInfo(name = "image") val image: ByteArray? = null,
)
