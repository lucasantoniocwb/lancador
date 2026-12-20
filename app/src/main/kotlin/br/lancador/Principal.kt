/*
 * Lançador — a tela inicial: os apps e atalhos visíveis, em ordem alfabética.
 * Toque: abre. Toque longo: informações do app.
 * Na barra de título, a previsão do tempo: um botão que atualiza tudo e abre os detalhes. Enquanto
 * essa atualização pedida pelo toque não termina, uma janela de espera trava a tela.
 *
 * Copyright (C) 2026 Lucas Antonio Ferreira de Oliveira
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package br.lancador

import android.app.ActionBar
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ListView
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher

class Principal : Activity(), AdapterView.OnItemClickListener, AdapterView.OnItemLongClickListener, OnBackInvokedCallback {
    private val itens = ArrayList<Item>()
    private var lista: ListView? = null
    private var adaptador: ArrayAdapter<Item>? = null
    private var botao: Button? = null
    private var espera: AlertDialog? = null

    /** Se a tela está à vista; só assim a busca terminada pode abrir a tela Previsão do tempo. */
    @JvmField var retomada = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val l = Lista.tela(this)
        val a = ArrayAdapter(this, android.R.layout.simple_list_item_1, itens)
        l.adapter = a
        l.onItemClickListener = this
        l.onItemLongClickListener = this
        lista = l
        adaptador = a

        // A barra de título inteira é o botão da previsão, no estilo de botão do sistema.
        val b = Button(this, null, android.R.attr.borderlessButtonStyle)
        b.isAllCaps = false // o texto é dado, não rótulo: fica como está
        b.gravity = Gravity.START or Gravity.CENTER_VERTICAL
        b.setOnClickListener { Tempo.tocar(this) }
        actionBar?.let {
            it.displayOptions = ActionBar.DISPLAY_SHOW_CUSTOM
            it.setCustomView(b, ActionBar.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        }
        botao = b

        // Voltar não fecha a tela inicial.
        onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, this)
        Lista.principal = this
        atualizar()
        Lista.iniciar(applicationContext)
        Tempo.principal = this
        Tempo.iniciar(applicationContext)
        tempoMudou()
    }

    override fun onResume() {
        super.onResume()
        retomada = true
        tempoMudou()
        Tempo.verificar(this)
    }

    override fun onPause() {
        retomada = false
        super.onPause()
    }

    override fun onDestroy() {
        espera?.dismiss()
        espera = null
        if (Lista.principal === this) Lista.principal = null
        if (Tempo.principal === this) Tempo.principal = null
        super.onDestroy()
    }

    /** Início: volta ao topo. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        lista?.setSelection(0)
    }

    override fun onBackInvoked() {
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        Tempo.permissao(this, grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED)
    }

    fun atualizar() {
        Lista.visiveis(itens)
        adaptador?.notifyDataSetChanged()
    }

    /** O estado da previsão mudou: refaz o texto da barra e abre ou fecha a janela de espera. */
    fun tempoMudou() {
        botao?.text = Tempo.barra(this)
        val travar = Tempo.atualizando && Tempo.esperando
        val j = espera
        if (travar && j == null && !isFinishing) {
            // Não fecha com Voltar nem com toque fora: some quando a atualização termina.
            val nova = AlertDialog.Builder(this).setMessage("Atualizando a previsão do tempo.").setCancelable(false).create()
            nova.setCanceledOnTouchOutside(false)
            nova.show()
            espera = nova
        } else if (!travar && j != null) {
            j.dismiss()
            espera = null
        }
    }

    override fun onItemClick(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
        Lista.abrir(this, itens[position])
    }

    override fun onItemLongClick(parent: AdapterView<*>?, view: View?, position: Int, id: Long): Boolean {
        Lista.informar(this, itens[position])
        return true
    }
}
