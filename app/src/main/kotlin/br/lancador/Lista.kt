/*
 * Lançador — a lista de apps e atalhos, mantida na memória enquanto o processo vive.
 *
 * Um fio próprio monta a lista: lê os nomes, ordena e só então entrega à tela. O sistema avisa
 * quando um app é instalado, removido ou muda, ou quando um atalho fixado muda; a lista é refeita
 * nesse momento, e não quando a tela aparece. Avisos seguidos viram uma só montagem.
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
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.provider.Settings
import android.view.View
import android.widget.ListView
import java.text.Collator
import java.util.Collections

/** Um item da lista. [alvo]: ComponentName (app), ShortcutInfo (atalho) ou null (Configurar tela). */
class Item(
    @JvmField val rotulo: String,
    @JvmField val chave: String,
    @JvmField val pacote: String,
    @JvmField val alvo: Any?,
) {
    override fun toString(): String = rotulo
}

object Lista : LauncherApps.Callback(), Runnable, Comparator<Item> {
    private const val VERDE = 0xFF33FF33.toInt()
    private const val OCULTOS = "ocultos"

    /** A tela principal, avisada quando a lista muda. */
    @JvmField var principal: Principal? = null

    private val ui = Handler(Looper.getMainLooper())
    private var fio: Handler? = null
    private var app: Context? = null
    private var la: LauncherApps? = null

    // Só o fio principal mexe nestes dois.
    private var todos: ArrayList<Item>? = null
    private var ocultos: HashSet<String>? = null

    // Só o fio da lista mexe nestes.
    private var lidos = false
    private var colador: Collator? = null
    private val comAtalho = HashSet<String>()

    /** Na primeira vez, liga o fio e os avisos do sistema; sempre pede uma lista nova. */
    fun iniciar(c: Context) {
        if (fio == null) {
            val t = HandlerThread("lista")
            t.start()
            val h = Handler(t.looper)
            val l = c.getSystemService(LauncherApps::class.java)
            app = c
            la = l
            fio = h
            l.registerCallback(this, h)
        }
        pedir()
    }

    private fun pedir() {
        val h = fio ?: return
        h.removeCallbacks(this)
        h.post(this)
    }

    /** Monta a lista, no fio da lista. */
    override fun run() {
        val c = app ?: return
        val l = la ?: return
        val lidosAgora = if (lidos) null else lerOcultos(c)
        lidos = true
        val eu = Process.myUserHandle()
        val novos = ArrayList<Item>()
        novos.add(Item("Configurar tela", "", c.packageName, null))
        for (a in l.getActivityList(null, eu)) {
            val n = a.componentName
            novos.add(Item(a.label.toString(), n.flattenToShortString(), n.packageName, n))
        }
        comAtalho.clear()
        if (l.hasShortcutHostPermission()) {
            val q = LauncherApps.ShortcutQuery()
            q.setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED)
            val atalhos = l.getShortcuts(q, eu)
            if (atalhos != null) for (s in atalhos) {
                if (!s.isEnabled) continue
                val r = s.shortLabel ?: s.longLabel ?: continue
                val p = s.`package`
                comAtalho.add(p)
                novos.add(Item(r.toString(), "#" + p + "/" + s.id, p, s))
            }
        }
        val col = Collator.getInstance() // no idioma do aparelho
        col.strength = Collator.PRIMARY // sem diferença de acentos nem de maiúsculas
        colador = col
        Collections.sort(novos, this)
        ui.post { aplicar(novos, lidosAgora) }
    }

    private fun lerOcultos(c: Context): HashSet<String> {
        val s = c.getSharedPreferences(OCULTOS, Context.MODE_PRIVATE).getStringSet(OCULTOS, null)
        return if (s == null) HashSet() else HashSet(s)
    }

    override fun compare(a: Item, b: Item): Int {
        val c = colador ?: return 0
        return c.compare(a.rotulo, b.rotulo)
    }

    private fun aplicar(novos: ArrayList<Item>, lidos: HashSet<String>?) {
        todos = novos
        if (ocultos == null) ocultos = lidos
        principal?.atualizar()
    }

    /** Os itens da tela principal: todos menos os ocultos. */
    fun visiveis(dest: ArrayList<Item>) {
        dest.clear()
        val t = todos ?: return
        val o = ocultos
        for (i in t) if (o == null || !o.contains(i.chave)) dest.add(i)
    }

    /** Os itens da tela Configurar tela: todos menos ela mesma. */
    fun configuraveis(dest: ArrayList<Item>) {
        dest.clear()
        val t = todos ?: return
        for (i in t) if (i.alvo != null) dest.add(i)
    }

    fun oculto(i: Item): Boolean {
        val o = ocultos ?: return false
        return o.contains(i.chave)
    }

    fun ocultar(i: Item, sim: Boolean) {
        val o = ocultos ?: return
        if (sim) o.add(i.chave) else o.remove(i.chave)
        app?.getSharedPreferences(OCULTOS, Context.MODE_PRIVATE)?.edit()?.putStringSet(OCULTOS, HashSet(o))?.apply()
        principal?.atualizar()
    }

    fun abrir(a: Activity, i: Item) {
        try {
            val alvo = i.alvo
            if (alvo is ComponentName) la?.startMainActivity(alvo, Process.myUserHandle(), null, null)
            else if (alvo is ShortcutInfo) la?.startShortcut(alvo, null, null)
            else a.startActivity(Intent(a, Configurar::class.java))
        } catch (e: Exception) {
        }
    }

    fun informar(a: Activity, i: Item) {
        try {
            a.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", i.pacote, null)))
        } catch (e: Exception) {
        }
    }

    /** A lista das duas telas: preta, sem divisórias, seleção em verde, abaixo das barras do sistema. */
    fun tela(a: Activity): ListView {
        val l = ListView(a)
        l.fitsSystemWindows = true
        l.divider = null
        l.selector = ColorDrawable(VERDE)
        l.overScrollMode = View.OVER_SCROLL_NEVER
        a.setContentView(l)
        return l
    }

    // Avisos do sistema, no fio da lista.
    override fun onPackageRemoved(packageName: String?, user: UserHandle?) = pedir()
    override fun onPackageAdded(packageName: String?, user: UserHandle?) = pedir()
    override fun onPackageChanged(packageName: String?, user: UserHandle?) = pedir()
    override fun onPackagesAvailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) = pedir()
    override fun onPackagesUnavailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) = pedir()

    /** Muitos apps mudam atalhos a toda hora; só interessa se houver atalho fixado envolvido. */
    override fun onShortcutsChanged(packageName: String, shortcuts: MutableList<ShortcutInfo>, user: UserHandle) {
        if (comAtalho.contains(packageName)) return pedir()
        for (s in shortcuts) if (s.isPinned) return pedir()
    }
}
