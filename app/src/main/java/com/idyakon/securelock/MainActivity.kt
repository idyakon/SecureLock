package com.idyakon.securelock

import android.app.Activity
import android.app.StatusBarManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var statusText: TextView
    private lateinit var adminButton: Button
    private lateinit var notificationButton: Button

    private val adminComponent by lazy {
        ComponentName(this, LockAdminReceiver::class.java)
    }
    private val listenerComponent by lazy {
        ComponentName(this, OHealthSleepNotificationListener::class.java)
    }
    private val policyManager by lazy {
        getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 36, 28, 28)
        }

        val title = TextView(this).apply {
            text = "Secure Lock"
            textSize = 28f
            gravity = Gravity.CENTER
        }
        statusText = TextView(this).apply {
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 24)
        }
        adminButton = Button(this).apply {
            text = "1. Включить права администратора"
            setOnClickListener { requestAdmin() }
        }
        val tileButton = Button(this).apply {
            text = "2. Добавить плитку в шторку"
            setOnClickListener { requestTile() }
        }
        notificationButton = Button(this).apply {
            text = "3. Разрешить уведомления OHealth"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        }
        val hint = TextView(this).apply {
            text = "Автоблокировка: Secure Lock распознаёт только уведомление OHealth «Кажется, вы заснули» об остановке воспроизведения. Для этого Android запрашивает доступ к уведомлениям; приложение обрабатывает только уведомления OHealth и не сохраняет их текст. Без такого уведомления автоматической блокировки не будет.\n\nРучная блокировка доступна через плитку Secure Lock."
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 0)
        }

        fun add(view: android.view.View) {
            root.addView(view, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ))
        }
        add(title)
        add(statusText)
        add(adminButton)
        add(tileButton)
        add(notificationButton)
        add(hint)
        setContentView(root)
        refreshStatus()
    }

    override fun onResume() {
        super.onResume()
        if (::statusText.isInitialized) refreshStatus()
    }

    private fun requestAdmin() {
        if (policyManager.isAdminActive(adminComponent)) {
            refreshStatus()
            return
        }
        val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent)
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Secure Lock использует разрешение только для блокировки экрана вручную или после специального уведомления OHealth."
            )
        }
        startActivity(intent)
    }

    private fun requestTile() {
        if (!policyManager.isAdminActive(adminComponent)) {
            Toast.makeText(this, "Сначала включите права администратора", Toast.LENGTH_LONG).show()
            return
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(this, "Откройте редактирование быстрых настроек и добавьте Secure Lock вручную", Toast.LENGTH_LONG).show()
            return
        }

        val statusBar = getSystemService(StatusBarManager::class.java)
        statusBar.requestAddTileService(
            ComponentName(this, SecureLockTileService::class.java),
            getString(R.string.tile_label),
            Icon.createWithResource(this, R.drawable.ic_secure_lock),
            mainExecutor
        ) { result ->
            val message = when (result) {
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> "Плитка добавлена"
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> "Плитка уже добавлена"
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> "Добавление отменено"
                else -> "Ответ системы: $result"
            }
            Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        }
    }

    private fun hasNotificationAccess(): Boolean {
        val enabled = Settings.Secure.getString(
            contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        return enabled.split(':').any { it == listenerComponent.flattenToString() }
    }

    private fun refreshStatus() {
        val adminActive = policyManager.isAdminActive(adminComponent)
        val listenerActive = hasNotificationAccess()
        statusText.text = "Администратор: " +
            (if (adminActive) "включён" else "не включён") +
            "\nДоступ к уведомлениям: " +
            (if (listenerActive) "разрешён" else "не разрешён")
        adminButton.isEnabled = !adminActive
        adminButton.text = if (adminActive) "Права администратора включены" else "1. Включить права администратора"
        notificationButton.text = if (listenerActive) {
            "Доступ к уведомлениям OHealth разрешён"
        } else {
            "3. Разрешить доступ к уведомлениям"
        }
    }
}