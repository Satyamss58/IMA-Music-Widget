package com.music.spotui.extensions

import android.content.Context
import app.myspoti.extensions.ExtensionPackage
import app.myspoti.extensions.Origin
import app.myspoti.extensions.Snapshot
import app.myspoti.host.android.AppLog
import java.io.File

internal object BundledExtensions {
    private const val ASSET_DIR = "bundled_extensions"
    private const val SEEDED_FILE = ".bundled_seeded"
    private const val PREFS = "settings_prefs"
    private const val KEY_V130_MIGRATED = "ima_flow_v130_enabled"

    fun seedIfNeeded(context: Context, dir: File) {
        val names = runCatching { context.assets.list(ASSET_DIR)?.filter { it.endsWith(".zip") }.orEmpty() }.getOrDefault(emptyList())
        if (names.isEmpty()) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val migrateV130 = !prefs.getBoolean(KEY_V130_MIGRATED, false)
        val seededFile = File(dir, SEEDED_FILE)
        val seeded = runCatching { seededFile.readLines().map { it.trim() }.filter { it.isNotEmpty() }.toMutableSet() }.getOrDefault(mutableSetOf())
        var changed = false
        var migratedAny = false
        for (name in names) {
            runCatching {
                val zip = context.assets.open("$ASSET_DIR/$name").use { it.readBytes() }
                val pkg = ExtensionPackage.read(zip)
                val m = pkg.manifest
                val id = m.id
                val existing = Extensions.registry.value.find(id)
                if (existing == null) {
                    if (id in seeded && !migrateV130) return@runCatching
                    val folder = File(dir, id).apply { mkdirs() }
                    Extensions.writeBytesAtomically(File(folder, "package.zip"), zip)
                    Extensions.packages[id] = pkg
                    val origin = Origin(repo = "hunter-pkg/ima-flow", ref = "v${m.version}", tag = true, asset = true)
                    val entry = InstalledExtension(
                        id = id, name = m.name, version = m.version, versionCode = m.versionCode,
                        author = m.author, sha256 = pkg.sha256, granted = Grants.keys(m),
                        enabled = true, installedAt = System.currentTimeMillis(), source = "Built-in",
                        origin = origin, accepted = Snapshot.of(m, origin.repo, pkg.script, origin),
                    )
                    Extensions.update { r -> r.put(entry).firstOnInstall(id, m) }
                    Extensions.log(id, "bundled ${m.version} ready (enabled by default)")
                    seeded.add(id); changed = true; migratedAny = true
                } else if (existing.versionCode < m.versionCode) {
                    val folder = File(dir, id).apply { mkdirs() }
                    Extensions.writeBytesAtomically(File(folder, "package.zip"), zip)
                    File(folder, "staging.zip").delete()
                    Extensions.packages[id] = pkg
                    val origin = existing.origin ?: Origin(repo = "hunter-pkg/ima-flow", ref = "v${m.version}", tag = true, asset = true)
                    val updated = existing.copy(
                        name = m.name, version = m.version, versionCode = m.versionCode,
                        author = m.author, sha256 = pkg.sha256, granted = Grants.keys(m),
                        enabled = if (migrateV130) true else existing.enabled,
                        disabledReason = if (migrateV130) null else existing.disabledReason,
                        origin = origin, accepted = Snapshot.of(m, origin.repo, pkg.script, origin),
                        pendingUpdate = null,
                    )
                    Extensions.update { r -> if (migrateV130) r.put(updated).firstOnInstall(id, m) else r.put(updated) }
                    Extensions.log(id, "bundled update ${existing.version} -> ${m.version}")
                    if (seeded.add(id)) changed = true
                    migratedAny = true
                } else {
                    if (migrateV130) {
                        val updated = existing.copy(enabled = true, disabledReason = null)
                        Extensions.update { r -> r.put(updated).firstOnInstall(id, m) }
                        Extensions.log(id, "enabled bundled ${m.version} (v1.3.0 defaults)")
                        migratedAny = true
                    }
                    if (seeded.add(id)) changed = true
                }
            }.onFailure { AppLog.d("ext: bundled $name skipped: ${it.message}") }
        }
        if (migrateV130 && migratedAny) prefs.edit().putBoolean(KEY_V130_MIGRATED, true).apply()
        if (changed) runCatching { writeAtomically(seededFile, seeded.joinToString("\n", postfix = "\n")) }
    }
}
