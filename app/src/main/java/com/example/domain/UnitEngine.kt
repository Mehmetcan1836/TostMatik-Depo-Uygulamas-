package com.example.domain

import com.example.data.local.ProductEntity
import java.math.BigDecimal
import java.math.RoundingMode

object UnitEngine {
    const val SCALE = 1000L

    fun parseToMilli(rawInput: String): Long? {
        val normalized = rawInput.trim()
            .replace(',', '.')
            .replace(" ", "")
        if (normalized.isEmpty()) return 0L
        return try {
            val bd = BigDecimal(normalized)
            if (bd < BigDecimal.ZERO) return null
            bd.multiply(BigDecimal(SCALE))
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    fun formatNumber(milli: Long): String {
        val negative = milli < 0
        val absMilli = kotlin.math.abs(milli)
        val whole = absMilli / SCALE
        val frac = absMilli % SCALE
        val sign = if (negative) "-" else ""
        return if (frac == 0L) {
            "$sign$whole"
        } else {
            val fracStr = frac.toString().padStart(3, '0').trimEnd('0')
            "$sign$whole,$fracStr"
        }
    }

    fun formatBase(milli: Long, baseUnit: String): String {
        return "${formatNumber(milli)} $baseUnit"
    }

    fun effectiveContainerMilli(product: ProductEntity, containerMilliOverride: Long = 0L): Long {
        return if (containerMilliOverride > 0L) containerMilliOverride else product.unitsPerContainerMilli
    }

    fun formatDetailedStock(
        milli: Long,
        product: ProductEntity,
        containerMilliOverride: Long = 0L
    ): String {
        val baseStr = formatBase(milli, product.baseUnit)
        val breakdown = formatPackageBreakdown(milli, product, containerMilliOverride)
        return if (breakdown.isNotEmpty()) "$breakdown ($baseStr)" else baseStr
    }

    fun formatPackageBreakdown(
        milli: Long,
        product: ProductEntity,
        containerMilliOverride: Long = 0L
    ): String {
        if (milli <= 0L) return ""
        val parts = mutableListOf<String>()
        var remaining = milli

        val containerSize = effectiveContainerMilli(product, containerMilliOverride)
        val containerLabel = product.containerName.ifBlank { if (containerSize > 0L) "Koli" else "" }

        if (containerLabel.isNotBlank() && containerSize > 0L && !containerLabel.equals(product.baseUnit, ignoreCase = true)) {
            val containers = remaining / containerSize
            if (containers > 0L) {
                parts += "$containers $containerLabel"
                remaining %= containerSize
            }
        }

        if (product.subUnitName.isNotBlank() && product.unitsPerSubUnitMilli > 0L && remaining > 0L) {
            val subs = remaining / product.unitsPerSubUnitMilli
            if (subs > 0L) {
                parts += "$subs ${product.subUnitName}"
                remaining %= product.unitsPerSubUnitMilli
            }
        }

        if (parts.isNotEmpty() && remaining > 0L) {
            parts += formatBase(remaining, product.baseUnit)
        }

        return parts.joinToString(" • ")
    }

    fun formatPalletHierarchy(product: ProductEntity): String {
        val items = mutableListOf<String>()
        if (product.baseUnit.equals("koli", ignoreCase = true)) {
            if (product.containersPerPallet > 0) {
                items += "1 Palet = ${product.containersPerPallet} Koli"
            }
            return if (items.isEmpty()) "Birim: koli" else items.joinToString("  |  ")
        }

        if (product.containersPerPallet > 0 && product.containerName.isNotBlank()) {
            items += "1 Palet = ${product.containersPerPallet} ${product.containerName}"
        }
        if (product.containerName.isNotBlank() && product.unitsPerContainerMilli > 0L) {
            val subInfo = if (product.subUnitName.isNotBlank() && product.unitsPerSubUnitMilli > 0L) {
                val subCount = product.unitsPerContainerMilli / product.unitsPerSubUnitMilli
                val rem = product.unitsPerContainerMilli % product.unitsPerSubUnitMilli
                if (rem == 0L && subCount > 0L) {
                    " ($subCount ${product.subUnitName} × ${formatBase(product.unitsPerSubUnitMilli, product.baseUnit)})"
                } else ""
            } else ""
            items += "1 ${product.containerName} = ${formatBase(product.unitsPerContainerMilli, product.baseUnit)}$subInfo"
        } else if (product.subUnitName.isNotBlank() && product.unitsPerSubUnitMilli > 0L) {
            items += "1 ${product.subUnitName} = ${formatBase(product.unitsPerSubUnitMilli, product.baseUnit)}"
        }
        return if (items.isEmpty()) "Birim: ${product.baseUnit}" else items.joinToString("  |  ")
    }

    fun convertUnitCountToMilli(countInput: String, unitSizeMilli: Long): Long? {
        val parsed = parseToMilli(countInput) ?: return null
        if (unitSizeMilli == SCALE) return parsed
        return try {
            val bd = BigDecimal(parsed)
                .multiply(BigDecimal(unitSizeMilli))
                .divide(BigDecimal(SCALE), 0, RoundingMode.HALF_UP)
            bd.longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    fun palletSizeMilli(product: ProductEntity): Long {
        if (product.baseUnit.equals("koli", ignoreCase = true) && product.containersPerPallet > 0) {
            return product.containersPerPallet.toLong() * SCALE
        }
        return if (product.containersPerPallet > 0 && product.unitsPerContainerMilli > 0L) {
            product.containersPerPallet.toLong() * product.unitsPerContainerMilli
        } else 0L
    }
}
