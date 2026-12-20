package com.example.zoomiespetapp.ui.events

import android.os.Bundle
import android.text.format.DateFormat
import android.util.Log
import android.view.View
import android.widget.ProgressBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import com.example.zoomiespetapp.R
import com.example.zoomiespetapp.data.model.PetEvent
import com.example.zoomiespetapp.data.repository.AuthRepository
import com.example.zoomiespetapp.data.repository.EventRepository
import com.example.zoomiespetapp.data.repository.UserRepository
import com.example.zoomiespetapp.ui.common.applySystemBarAndImePadding
import com.example.zoomiespetapp.ui.common.enableLightEdgeToEdge
import com.example.zoomiespetapp.ui.common.setUpScreenHeader
import com.example.zoomiespetapp.ui.common.showFieldErrors
import com.example.zoomiespetapp.ui.common.validateText
import com.google.android.material.button.MaterialButton
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.DateValidatorPointForward
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import java.util.Calendar
import java.util.Date
import java.util.TimeZone

class EventEditorActivity : AppCompatActivity() {

    private val authRepository = AuthRepository()
    private val userRepository = UserRepository()
    private val eventRepository = EventRepository()

    // Picked values survive rotation through the saved instance state.
    private var dateMillisUtc: Long? = null
    private var hour: Int? = null
    private var minute: Int? = null
    private var username = ""

    private lateinit var tilTitle: TextInputLayout
    private lateinit var tilCategory: TextInputLayout
    private lateinit var tilDate: TextInputLayout
    private lateinit var tilTime: TextInputLayout
    private lateinit var tilLocation: TextInputLayout
    private lateinit var tilDetails: TextInputLayout
    private lateinit var etTitle: TextInputEditText
    private lateinit var actvCategory: MaterialAutoCompleteTextView
    private lateinit var etDate: TextInputEditText
    private lateinit var etTime: TextInputEditText
    private lateinit var etLocation: TextInputEditText
    private lateinit var etDetails: TextInputEditText
    private lateinit var btnCreate: MaterialButton
    private lateinit var progress: ProgressBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableLightEdgeToEdge()
        setContentView(R.layout.activity_event_editor)
        findViewById<View>(R.id.main).applySystemBarAndImePadding()
        setUpScreenHeader(R.string.event_editor_title)

        tilTitle = findViewById(R.id.til_event_title)
        tilCategory = findViewById(R.id.til_event_category)
        tilDate = findViewById(R.id.til_event_date)
        tilTime = findViewById(R.id.til_event_time)
        tilLocation = findViewById(R.id.til_event_location)
        tilDetails = findViewById(R.id.til_event_details)
        etTitle = findViewById(R.id.et_event_title)
        actvCategory = findViewById(R.id.actv_event_category)
        etDate = findViewById(R.id.et_event_date)
        etTime = findViewById(R.id.et_event_time)
        etLocation = findViewById(R.id.et_event_location)
        etDetails = findViewById(R.id.et_event_details)
        btnCreate = findViewById(R.id.btn_create_event)
        progress = findViewById(R.id.progress_event_editor)

        savedInstanceState?.let { state ->
            dateMillisUtc = state.getLong(STATE_DATE, -1L).takeIf { it >= 0 }
            hour = state.getInt(STATE_HOUR, -1).takeIf { it >= 0 }
            minute = state.getInt(STATE_MINUTE, -1).takeIf { it >= 0 }
        }
        showPickedValues()

        etTitle.doAfterTextChanged { tilTitle.error = null }
        etLocation.doAfterTextChanged { tilLocation.error = null }
        etDetails.doAfterTextChanged { tilDetails.error = null }
        etDate.setOnClickListener { pickDate() }
        etTime.setOnClickListener { pickTime() }
        actvCategory.setOnItemClickListener { _, _, _, _ -> tilCategory.error = null }
        btnCreate.setOnClickListener { createEvent() }

        authRepository.currentUser?.uid?.let { uid ->
            userRepository.getUser(uid) { result -> username = result.getOrNull()?.username.orEmpty() }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        dateMillisUtc?.let { outState.putLong(STATE_DATE, it) }
        hour?.let { outState.putInt(STATE_HOUR, it) }
        minute?.let { outState.putInt(STATE_MINUTE, it) }
    }

    private fun pickDate() {
        val constraints = CalendarConstraints.Builder()
            .setValidator(DateValidatorPointForward.now())
            .build()
        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText(R.string.hint_event_date)
            .setSelection(dateMillisUtc ?: MaterialDatePicker.todayInUtcMilliseconds())
            .setCalendarConstraints(constraints)
            .build()
        picker.addOnPositiveButtonClickListener { selection ->
            dateMillisUtc = selection
            tilDate.error = null
            showPickedValues()
        }
        picker.show(supportFragmentManager, TAG_DATE_PICKER)
    }

    private fun pickTime() {
        val now = Calendar.getInstance()
        val format = if (DateFormat.is24HourFormat(this)) TimeFormat.CLOCK_24H else TimeFormat.CLOCK_12H
        val picker = MaterialTimePicker.Builder()
            .setTimeFormat(format)
            .setHour(hour ?: now.get(Calendar.HOUR_OF_DAY))
            .setMinute(minute ?: 0)
            .setTitleText(R.string.hint_event_time)
            .build()
        picker.addOnPositiveButtonClickListener {
            hour = picker.hour
            minute = picker.minute
            tilTime.error = null
            showPickedValues()
        }
        picker.show(supportFragmentManager, TAG_TIME_PICKER)
    }

    private fun showPickedValues() {
        val dateFormat = DateFormat.getMediumDateFormat(this)
        val timeFormat = DateFormat.getTimeFormat(this)
        etDate.setText(localDateAt(0, 0)?.let(dateFormat::format).orEmpty())
        val timeOfDay = hour?.let { h ->
            Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, h)
                set(Calendar.MINUTE, minute ?: 0)
            }.time
        }
        etTime.setText(timeOfDay?.let(timeFormat::format).orEmpty())
    }

    // The date picker works in UTC midnight, so the day is read in UTC and rebuilt in local time.
    private fun localDateAt(h: Int, m: Int): Date? {
        val millis = dateMillisUtc ?: return null
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = millis }
        return Calendar.getInstance().apply {
            clear()
            set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH), h, m)
        }.time
    }

    private fun combinedDate(): Date? {
        val h = hour ?: return null
        return localDateAt(h, minute ?: 0)
    }

    private fun createEvent() {
        val uid = authRepository.currentUser?.uid ?: return
        val title = etTitle.text.toString().trim()
        val category = actvCategory.text.toString()
        val location = etLocation.text.toString().trim()
        val details = etDetails.text.toString().trim()
        val eventDate = combinedDate()

        val dateError = if (dateMillisUtc == null) R.string.error_date_required else null
        val timeError = when {
            hour == null -> R.string.error_time_required
            eventDate != null && eventDate.before(Date()) -> R.string.error_event_in_past
            else -> null
        }
        val categories = resources.getStringArray(R.array.event_categories)
        val valid = showFieldErrors(
            listOf(
                tilTitle to validateText(title, MAX_TITLE, R.string.error_event_title_required, R.string.error_event_title_too_long),
                tilCategory to (if (category in categories) null else R.string.error_category_required),
                tilDate to dateError,
                tilTime to timeError,
                tilLocation to validateText(location, MAX_LOCATION, R.string.error_location_required, R.string.error_location_too_long),
                tilDetails to validateText(details, MAX_DETAILS, null, R.string.error_details_too_long)
            )
        )
        if (!valid || eventDate == null) return

        val event = PetEvent(
            userId = uid,
            username = username,
            title = title,
            category = category,
            location = location,
            details = details,
            eventDate = eventDate
        )
        setLoading(true)
        eventRepository.createEvent(event) { result ->
            setLoading(false)
            result
                .onSuccess {
                    Toast.makeText(this, R.string.message_event_created, Toast.LENGTH_SHORT).show()
                    finish()
                }
                .onFailure { error ->
                    Log.w(TAG, "Creating event failed", error)
                    Toast.makeText(this, R.string.error_save_failed, Toast.LENGTH_LONG).show()
                }
        }
    }

    private fun setLoading(loading: Boolean) {
        btnCreate.isEnabled = !loading
        progress.visibility = if (loading) View.VISIBLE else View.GONE
    }

    private companion object {
        const val TAG = "EventEditorActivity"
        const val TAG_DATE_PICKER = "event_date_picker"
        const val TAG_TIME_PICKER = "event_time_picker"
        const val STATE_DATE = "state_date"
        const val STATE_HOUR = "state_hour"
        const val STATE_MINUTE = "state_minute"
        const val MAX_TITLE = 60
        const val MAX_LOCATION = 80
        const val MAX_DETAILS = 300
    }
}
