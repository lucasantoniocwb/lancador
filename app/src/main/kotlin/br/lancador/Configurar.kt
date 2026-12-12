/*
 * Lançador — Configurar tela: marcar oculta, desmarcar mostra, um ou vários.
 * Toque longo: menu com Abrir e Informações do app, sem mudar a marca.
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
import android.os.Bundle
import android.view.ContextMenu
import android.view.MenuItem
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.ListView

class Configurar : Activity(), AdapterView.OnItemClickListener {
    private val itens = ArrayList<Item>()
    private var lista: ListView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val l = Lista.tela(this)
        Lista.configuraveis(itens)
        l.choiceMode = ListView.CHOICE_MODE_MULTIPLE
        l.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_multiple_choice, itens)
        for (p in 0 until itens.size) if (Lista.oculto(itens[p])) l.setItemChecked(p, true)
        l.onItemClickListener = this
        registerForContextMenu(l)
        lista = l
    }

    override fun onItemClick(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
        val l = lista ?: return
        Lista.ocultar(itens[position], l.isItemChecked(position))
    }

    override fun onCreateContextMenu(menu: ContextMenu?, v: View?, menuInfo: ContextMenu.ContextMenuInfo?) {
        menu?.add(0, 0, 0, "Abrir")
        menu?.add(0, 1, 0, "Informações do app")
    }

    override fun onContextItemSelected(item: MenuItem): Boolean {
        val info = item.menuInfo
        if (info is AdapterView.AdapterContextMenuInfo) {
            val i = itens[info.position]
            if (item.itemId == 0) Lista.abrir(this, i) else Lista.informar(this, i)
        }
        return true
    }
}
