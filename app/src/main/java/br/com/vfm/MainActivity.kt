package br.com.vfm

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.documentfile.provider.DocumentFile
import java.io.IOException

class MainActivity : Activity() {
    private val requestSource = 100
    private val requestDestination = 101
    private var sourceRoot: DocumentFile? = null
    private var destinationRoot: DocumentFile? = null
    private var selectedFile: DocumentFile? = null
    private lateinit var status: TextView
    private lateinit var list: ListView
    private lateinit var adapter: ArrayAdapter<String>
    private val entries = mutableListOf<DocumentFile>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
    }

    private fun buildUi() {
        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 20, 28, 20)
            setBackgroundColor(0xFF101820.toInt())
        }
        val title = TextView(this).apply {
            text = "VENTOY FILE MANAGER"
            textSize = 25f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER_VERTICAL
        }
        status = TextView(this).apply {
            text = "Escolha a pasta de origem e a pasta de destino."
            textSize = 16f
            setTextColor(0xFFB9D4E8.toInt())
            setPadding(0, 8, 0, 12)
        }
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(makeButton("Selecionar origem") { chooseFolder(requestSource) })
        actions.addView(makeButton("Selecionar destino") { chooseFolder(requestDestination) })
        actions.addView(makeButton("Atualizar lista") { refreshList() })
        val fileActions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fileActions.addView(makeButton("Copiar selecionado") { transfer(false) })
        fileActions.addView(makeButton("Mover selecionado") { transfer(true) })
        fileActions.addView(makeButton("Limpar seleção") {
            selectedFile = null
            status.text = "Seleção limpa."
        })
        adapter = ArrayAdapter(this, android.R.layout.simple_list_item_activated_1, mutableListOf())
        list = ListView(this).apply {
            this.adapter = this@MainActivity.adapter
            choiceMode = ListView.CHOICE_MODE_SINGLE
            setOnItemClickListener { _, _, position, _ ->
                val item = entries.getOrNull(position) ?: return@setOnItemClickListener
                if (item.isDirectory) {
                    sourceRoot = item
                    selectedFile = null
                    refreshList()
                } else {
                    selectedFile = item
                    status.text = "Selecionado: ${item.name ?: "arquivo"}"
                }
            }
            setOnItemLongClickListener { _, _, position, _ ->
                val item = entries.getOrNull(position) ?: return@setOnItemLongClickListener true
                if (item.isFile) {
                    selectedFile = item
                    status.text = "Selecionado: ${item.name ?: "arquivo"}"
                }
                true
            }
        }
        outer.addView(title)
        outer.addView(status)
        outer.addView(actions)
        outer.addView(fileActions)
        outer.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(outer)
    }

    private fun makeButton(label: String, action: () -> Unit): Button =
        Button(this).apply {
            text = label
            isFocusable = true
            isFocusableInTouchMode = true
            setOnClickListener { action() }
        }

    private fun chooseFolder(request: Int) {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        startActivityForResult(intent, request)
    }

    @Deprecated("Legacy callback retained for broad Android TV compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data?.data == null) return
        val uri: Uri = data.data!!
        val flags = data.flags and (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        try { contentResolver.takePersistableUriPermission(uri, flags) } catch (_: SecurityException) { }
        val folder = DocumentFile.fromTreeUri(this, uri)
        if (folder == null || !folder.canRead()) {
            status.text = "Não foi possível abrir essa pasta."
            return
        }
        if (requestCode == requestSource) {
            sourceRoot = folder
            status.text = "Origem selecionada: ${folder.name}"
            refreshList()
        } else if (requestCode == requestDestination) {
            destinationRoot = folder
            status.text = "Destino selecionado: ${folder.name}"
        }
    }

    private fun refreshList() {
        val root = sourceRoot
        entries.clear()
        selectedFile = null
        if (root == null) {
            status.text = "Selecione primeiro a pasta de origem."
            adapter.clear()
            return
        }
        try {
            entries.addAll(root.listFiles().sortedWith(compareByDescending<DocumentFile> { it.isDirectory }.thenBy { it.name?.lowercase() ?: "" }))
            adapter.clear()
            adapter.addAll(entries.map { (if (it.isDirectory) "📁  " else "📄  ") + (it.name ?: "(sem nome)") })
            status.text = "${entries.size} item(ns) em ${root.name ?: "pasta"} • Toque/clique para selecionar."
        } catch (e: Exception) {
            status.text = "Erro ao listar: ${e.message}"
        }
    }

    private fun transfer(move: Boolean) {
        val file = selectedFile
        val dest = destinationRoot
        if (file == null || dest == null) {
            status.text = "Selecione um arquivo e uma pasta de destino."
            return
        }
        if (file.isDirectory) {
            status.text = "Na versão inicial, selecione um arquivo, não uma pasta."
            return
        }
        try {
            val name = file.name ?: "arquivo"
            if (dest.findFile(name) != null) {
                status.text = "Já existe um arquivo com esse nome no destino."
                return
            }
            val output = dest.createFile(file.type ?: "application/octet-stream", name)
                ?: throw IOException("Não foi possível criar o arquivo no destino.")
            contentResolver.openInputStream(file.uri).use { input ->
                if (input == null) throw IOException("Não foi possível ler o arquivo.")
                contentResolver.openOutputStream(output.uri, "w").use { out ->
                    if (out == null) throw IOException("Não foi possível gravar no destino.")
                    input.copyTo(out)
                    out.flush()
                }
            }
            if (move && !file.delete()) {
                status.text = "Copiado, mas não foi possível apagar a origem. Confira os dois lados."
            } else {
                status.text = if (move) "Arquivo movido com sucesso." else "Arquivo copiado com sucesso."
            }
            refreshList()
        } catch (e: Exception) {
            status.text = "Falha na transferência: ${e.message ?: e.javaClass.simpleName}"
        }
    }
}
