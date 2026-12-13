package ua.kpi.attachments

import ua.kpi.dataexchange.csv.CsvTable
import ua.kpi.stations.model.LightingStation

object AttachmentCsv {
    val HEADER = listOf("station_code", "name", "kind", "mime", "size_bytes", "added_at_ms")

    fun toTable(attachments: List<Attachment>, stations: List<LightingStation>): CsvTable {
        val codes = stations.associate { it.id to it.code }
        return CsvTable(
            header = HEADER,
            rows = attachments.map { a ->
                listOf(
                    codes[a.stationId] ?: a.stationId.toString(),
                    a.displayName,
                    a.kind.title,
                    a.mimeType,
                    a.sizeBytes.toString(),
                    a.addedAtMs.toString()
                )
            }
        )
    }
}
