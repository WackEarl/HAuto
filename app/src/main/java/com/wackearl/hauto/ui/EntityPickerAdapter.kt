package com.wackearl.hauto.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.wackearl.hauto.R
import com.wackearl.hauto.config.PickerRow

class EntityPickerAdapter(
    private val onToggle: (entityId: String, checked: Boolean) -> Unit,
    private val onMoveUp: (selectedIndex: Int) -> Unit,
    private val onMoveDown: (selectedIndex: Int) -> Unit,
    private val onRename: (entityId: String, currentTitle: String) -> Unit,
) : ListAdapter<PickerRow, EntityPickerAdapter.RowViewHolder>(RowDiffCallback) {

    init {
        setHasStableIds(true)
    }

    override fun getItemId(position: Int): Long = getItem(position).entityId.hashCode().toLong()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RowViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_entity_picker, parent, false)
        return RowViewHolder(view)
    }

    override fun onBindViewHolder(holder: RowViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class RowViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val checkbox: CheckBox = itemView.findViewById(R.id.checkbox_selected)
        private val textTitle: TextView = itemView.findViewById(R.id.text_title)
        private val textSubtitle: TextView = itemView.findViewById(R.id.text_subtitle)
        private val actionsContainer: View = itemView.findViewById(R.id.container_selected_actions)
        private val buttonRename: Button = itemView.findViewById(R.id.button_rename)
        private val buttonMoveUp: Button = itemView.findViewById(R.id.button_move_up)
        private val buttonMoveDown: Button = itemView.findViewById(R.id.button_move_down)

        fun bind(row: PickerRow) {
            checkbox.setOnCheckedChangeListener(null)
            checkbox.isChecked = row.isSelected
            textTitle.text = row.displayTitle
            textSubtitle.text = row.subtitle

            checkbox.setOnCheckedChangeListener { _, isChecked ->
                onToggle(row.entityId, isChecked)
            }
            itemView.setOnClickListener {
                onToggle(row.entityId, !row.isSelected)
            }

            if (row.isSelected) {
                actionsContainer.visibility = View.VISIBLE
                buttonMoveUp.isEnabled = row.selectedIndex > 0
                buttonMoveDown.isEnabled = row.selectedIndex < row.selectedCount - 1
                buttonMoveUp.setOnClickListener { onMoveUp(row.selectedIndex) }
                buttonMoveDown.setOnClickListener { onMoveDown(row.selectedIndex) }
                buttonRename.setOnClickListener { onRename(row.entityId, row.displayTitle) }
            } else {
                actionsContainer.visibility = View.GONE
            }
        }
    }

    private object RowDiffCallback : DiffUtil.ItemCallback<PickerRow>() {
        override fun areItemsTheSame(oldItem: PickerRow, newItem: PickerRow): Boolean =
            oldItem.entityId == newItem.entityId

        override fun areContentsTheSame(oldItem: PickerRow, newItem: PickerRow): Boolean =
            oldItem == newItem
    }
}
