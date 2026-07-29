package project.project2

import android.content.Intent
import android.os.Bundle
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import project.project2.databinding.ActivityMainBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var auth: FirebaseAuth
    private lateinit var chatAdapter: ChatAdapter

    // Use the Message class from your own package
    private val messages = mutableListOf<Message>()
    private var currentUserName = "User"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        auth = FirebaseAuth.getInstance()

        setupRecyclerView()
        setupClickListeners()
        checkUserAuthentication()
    }

    private fun setupRecyclerView() {
        chatAdapter = ChatAdapter(messages, currentUserName)
        binding.recyclerViewMessages.apply {
            layoutManager = LinearLayoutManager(this@MainActivity).apply {
                stackFromEnd = true
            }
            adapter = chatAdapter
        }
    }

    private fun setupClickListeners() {
        binding.buttonSend.setOnClickListener {
            sendMessage()
        }

        binding.buttonSetName.setOnClickListener {
            showNameDialog()
        }
    }

    private fun checkUserAuthentication() {
        val user = auth.currentUser
        if (user == null) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        } else {
            currentUserName = user.email?.substringBefore("@") ?: "User"
            binding.textViewCurrentName.text = "Chatting as: $currentUserName"
            chatAdapter.updateCurrentUserName(currentUserName)
            listenForMessages()
        }
    }

    private fun listenForMessages() {
        val database = FirebaseDatabase.getInstance()
        val messagesRef = database.getReference("messages")

        messagesRef.addValueEventListener(object : ValueEventListener {
            // Updated to non-nullable DataSnapshot to match Firebase interface
            override fun onDataChange(snapshot: DataSnapshot) {
                messages.clear()
                for (messageSnapshot in snapshot.children) {
                    val message = messageSnapshot.getValue(Message::class.java)
                    message?.let {
                        messages.add(it)
                    }
                }
                messages.sortBy { it.timestamp }
                chatAdapter.notifyDataSetChanged()
                binding.recyclerViewMessages.scrollToPosition(messages.size - 1)
            }

            override fun onCancelled(error: DatabaseError) {
                Toast.makeText(this@MainActivity, "Failed to load messages", Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun sendMessage() {
        val messageText = binding.editTextMessage.text?.toString()?.trim() ?: ""
        if (messageText.isEmpty()) {
            Toast.makeText(this, "Please enter a message", Toast.LENGTH_SHORT).show()
            return
        }

        val database = FirebaseDatabase.getInstance()
        val messagesRef = database.getReference("messages")
        val messageId = messagesRef.push().key ?: return

        val timestamp = System.currentTimeMillis()
        val timeString = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))

        // Create message using your local Message model
        val message = Message(
            id = messageId,
            text = messageText,
            sender = currentUserName,
            timestamp = timestamp,
            timeString = timeString
        )

        messagesRef.child(messageId).setValue(message)
            .addOnSuccessListener {
                binding.editTextMessage.text?.clear()
            }
            .addOnFailureListener {
                Toast.makeText(this, "Failed to send message", Toast.LENGTH_SHORT).show()
            }
    }

    private fun showNameDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Set Your Name")
            .setView(R.layout.dialog_set_name)
            .setPositiveButton("Save") { dialog, _ ->
                val alertDialog = dialog as? AlertDialog
                val editText = alertDialog?.findViewById<EditText>(R.id.editTextName)

                // Fixed: Used ?. and ?: to handle nullability of the EditText text
                val name = editText?.text?.toString()?.trim() ?: ""

                if (name.isNotEmpty()) {
                    currentUserName = name
                    binding.textViewCurrentName.text = "Chatting as: $name"
                    chatAdapter.updateCurrentUserName(name)
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}