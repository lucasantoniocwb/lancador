/*
 * Lançador — a tela inicial: os apps e atalhos visíveis, em ordem alfabética.
 * Toque: abre. Toque longo: informações do app.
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

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.ListView
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher

class Principal : Activity(), AdapterView.OnItemClickListener, AdapterView.OnItemLongClickListener, OnBackInvokedCallback {
    private val itens = ArrayList<Item>()
    private var lista: ListView? = null
    private var adaptador: ArrayAdapter<Item>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val l = Lista.tela(this)
        val a = ArrayAdapter(this, android.R.layout.simple_list_item_1, itens)
        l.adapter = a
        l.onItemClickListener = this
        l.onItemLongClickListener = this
        lista = l
        adaptador = a
        // Voltar não fecha a tela inicial.
        onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, this)
        Lista.principal = this
        atualizar()
        Lista.iniciar(applicationContext)
    }

    override fun onDestroy() {
        if (Lista.principal === this) Lista.principal = null
        super.onDestroy()
    }

    /** Início: volta ao topo. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        lista?.setSelection(0)
    }

    override fun onBackInvoked() {
    }

    fun atualizar() {
        Lista.visiveis(itens)
        adaptador?.notifyDataSetChanged()
    }

    override fun onItemClick(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
        Lista.abrir(this, itens[position])
    }

    override fun onItemLongClick(parent: AdapterView<*>?, view: View?, position: Int, id: Long): Boolean {
        Lista.informar(this, itens[position])
        return true
    }
}
