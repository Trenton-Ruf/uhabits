/*
 * Copyright (C) 2016-2025 Álinson Santos Xavier <git@axavier.org>
 *
 * This file is part of Loop Habit Tracker.
 *
 * Loop Habit Tracker is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by the
 * Free Software Foundation, either version 3 of the License, or (at your
 * option) any later version.
 *
 * Loop Habit Tracker is distributed in the hope that it will be useful, but
 * WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY
 * or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for
 * more details.
 *
 * You should have received a copy of the GNU General Public License along
 * with this program. If not, see <http://www.gnu.org/licenses/>.
 */

package org.isoron.uhabits.widgets

import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import org.isoron.uhabits.HabitsApplication
import org.isoron.uhabits.R
import org.isoron.uhabits.core.models.Entry
import org.isoron.uhabits.core.models.Habit
import org.isoron.uhabits.core.utils.DateUtils.Companion.getTodayWithOffset
import org.isoron.uhabits.intents.IntentFactory
import org.isoron.uhabits.intents.PendingIntentFactory

class TodoListWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        return TodoListRemoteViewsFactory(this.applicationContext, intent)
    }
}

internal class TodoListRemoteViewsFactory(private val context: Context, intent: Intent) :
    RemoteViewsService.RemoteViewsFactory {
    private var filteredHabits: List<Habit> = emptyList()

    override fun onCreate() {}
    override fun onDestroy() {}
    
    override fun getCount(): Int {
        return filteredHabits.size
    }

    override fun getViewAt(position: Int): RemoteViews? {
        if (position < 0 || position >= filteredHabits.size) return null
        val habit = filteredHabits[position]
        
        val remoteViews = RemoteViews(context.packageName, R.layout.todo_list_item)
        remoteViews.setTextViewText(R.id.habitName, habit.name)

        if (habit.isNumerical) {
            val today = getTodayWithOffset()
            var value = habit.computedEntries.get(today).value
            if (value == Entry.UNKNOWN) {
                value = 0
            }
            val target = habit.targetValue
            val unit = habit.unit
            // Check for integer display to avoid unnecessary decimals
            val valueDisplay = if (value % 1000 == 0) {
                (value / 1000).toString()
            } else {
                (value / 1000.0).toString()
            }
            val targetDisplay = if (target % 1.0 == 0.0) {
                target.toInt().toString()
            } else {
                target.toString()
            }
            
            val valueText = "$valueDisplay / $targetDisplay $unit"
            remoteViews.setTextViewText(R.id.habitValue, valueText)
            remoteViews.setViewVisibility(R.id.habitValue, View.VISIBLE)

            // Setup increment button
            remoteViews.setViewVisibility(R.id.incrementButton, View.VISIBLE)
            val factory = PendingIntentFactory(context, IntentFactory())
            val incrementIntent = factory.todoListIncrementFillIn(habit, today)
            remoteViews.setOnClickFillInIntent(R.id.incrementButton, incrementIntent)
        } else {
            remoteViews.setViewVisibility(R.id.habitValue, View.GONE)
            remoteViews.setViewVisibility(R.id.incrementButton, View.GONE)
        }

        val factory = PendingIntentFactory(context, IntentFactory())
        val intent = factory.todoListClickFillIn(habit, getTodayWithOffset())
        
        remoteViews.setOnClickFillInIntent(R.id.todo_list_item_layout, intent)
        
        return remoteViews
    }

    override fun getLoadingView(): RemoteViews? {
        return null
    }

    override fun getViewTypeCount(): Int {
        return 1
    }

    override fun getItemId(position: Int): Long {
        return filteredHabits[position].id ?: position.toLong()
    }

    override fun hasStableIds(): Boolean {
        return true
    }

    override fun onDataSetChanged() {
        val app = context.applicationContext as HabitsApplication
        val habitList = app.component.habitList
        
        val habits = habitList.toList()
        
        // Refresh computed entries to ensure we have the latest status
        for (habit in habits) {
            habit.recompute()
        }
        
        filteredHabits = habits.filter { habit ->
            !habit.isArchived && !habit.isCompletedToday()
        }.sortedBy { it.position }
    }
}
