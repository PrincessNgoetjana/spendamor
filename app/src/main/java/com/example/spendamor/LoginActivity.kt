val btnLogin = findViewById<Button>(R.id.btnLogin)

btnLogin.setOnClickListener {
    startActivity(Intent(this, MainActivity::class.java))
}