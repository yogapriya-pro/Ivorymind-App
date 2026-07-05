package com.example.parentmode

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/**
 * EditProfileActivity
 * Pre-fills fields with existing data from SharedPreferences (set during Registration).
 * On save, writes the updated values back to the same SharedPreferences file.
 */
class EditProfileActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_edit_profile)

        val prefs = getSharedPreferences(ProfileActivity.PREFS_USER, MODE_PRIVATE)

        val nameField  = findViewById<EditText>(R.id.editName)
        val emailField = findViewById<EditText>(R.id.editEmail)
        val ageField   = findViewById<EditText>(R.id.editAge)
        val yearField  = findViewById<EditText>(R.id.editYear)   // e.g. Sophomore
        val saveBtn    = findViewById<Button>(R.id.saveProfileBtn)
        val cancelBtn  = findViewById<Button>(R.id.cancelEditBtn)

        // Pre-fill with current values
        nameField.setText(prefs.getString(ProfileActivity.KEY_NAME,  ""))
        emailField.setText(prefs.getString(ProfileActivity.KEY_EMAIL, ""))
        ageField.setText(prefs.getString(ProfileActivity.KEY_AGE,   ""))
        yearField.setText(prefs.getString(ProfileActivity.KEY_YEAR,  ""))

        saveBtn.setOnClickListener {
            val newName  = nameField.text.toString().trim()
            val newEmail = emailField.text.toString().trim()
            val newAge   = ageField.text.toString().trim()
            val newYear  = yearField.text.toString().trim()

            if (newName.isEmpty()) {
                nameField.error = "Name cannot be empty"
                return@setOnClickListener
            }

            prefs.edit()
                .putString(ProfileActivity.KEY_NAME,  newName)
                .putString(ProfileActivity.KEY_EMAIL, newEmail)
                .putString(ProfileActivity.KEY_AGE,   newAge)
                .putString(ProfileActivity.KEY_YEAR,  newYear)
                .apply()

            Toast.makeText(this, "Profile updated!", Toast.LENGTH_SHORT).show()
            finish()   // Back to ProfileActivity which will refresh in onResume
        }

        cancelBtn.setOnClickListener { finish() }
    }
}