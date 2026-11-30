package org.opensearch.commons.alerting.model

import org.opensearch.core.common.io.stream.StreamInput
import org.opensearch.core.common.io.stream.StreamOutput
import org.opensearch.core.common.io.stream.Writeable
import org.opensearch.core.xcontent.ToXContent
import org.opensearch.core.xcontent.ToXContentObject
import org.opensearch.core.xcontent.XContentBuilder
import org.opensearch.core.xcontent.XContentParser
import org.opensearch.core.xcontent.XContentParserUtils
import java.io.IOException

data class DataSources(
    /** Configures a custom query index name for the monitor. Creates a new index if index with given name not present.*/
    val queryIndex: String = ScheduledJob.DOC_LEVEL_QUERIES_INDEX,

    /** Configures a custom index to store findings for a monitor. Creates a new index if index with given name not present.
     *  If index is pre-existing, mapping is updated*/
    val findingsIndex: String = ".opensearch-alerting-finding-history-write", // AlertIndices.FINDING_HISTORY_WRITE_INDEX

    /** Configures a custom index pattern for  findingsIndex alias.*/
    val findingsIndexPattern: String? = "<.opensearch-alerting-finding-history-{now/d}-1>", // AlertIndices.FINDING_HISTORY_INDEX_PATTERN

    /** Configures a custom index to store alerts for a monitor. Creates a new index if index with given name not present.
     *  If index is pre-existing, mapping is updated. */
    val alertsIndex: String = ".opendistro-alerting-alerts", // AlertIndices.ALERT_INDEX

    /** Configures a custom index alias to store historic alerts for a monitor.*/
    val alertsHistoryIndex: String? = ".opendistro-alerting-alert-history-write", // AlertIndices.ALERT_HISTORY_WRITE_INDEX

    /** Configures a custom index pattern for alertHistoryIndex alias.*/
    val alertsHistoryIndexPattern: String? = "<.opendistro-alerting-alert-history-{now/d}-1>", // AlertIndices.ALERT_HISTORY_INDEX_PATTERN

    /** Configures a custom index alias to store comments associated with alerts.*/
    val commentsIndex: String? = DEFAULT_COMMENTS_INDEX, // CommentsIndices.COMMENTS_HISTORY_WRITE_INDEX

    /** Configures a custom index pattern for commentsIndex alias.*/
    val commentsIndexPattern: String? = DEFAULT_COMMENTS_INDEX_PATTERN, // CommentsIndices.COMMENTS_HISTORY_INDEX_PATTERN

    /** Configures custom mappings by field type for query index.
     * Custom query index mappings are configurable, only if a custom query index is configured too. */
    val queryIndexMappingsByType: Map<String, Map<String, String>> = mapOf(),

    /** Configures flag to enable or disable creating and storing findings. */
    val findingsEnabled: Boolean? = false

) : Writeable, ToXContentObject {

    init {
        require(queryIndex.isNotEmpty()) {
            "Query index cannot be empty"
        }
        require(findingsIndex.isNotEmpty()) {
            "Findings index cannot be empty"
        }
        require(alertsIndex.isNotEmpty()) {
            "Alerts index cannot be empty"
        }
        if (queryIndexMappingsByType.isNotEmpty()) {
            require(queryIndex != ScheduledJob.DOC_LEVEL_QUERIES_INDEX) {
                "Custom query index mappings are configurable only if a custom query index is configured too."
            }
            require(queryIndexMappingsByType["text"]?.containsKey("analyzer") == true) {
                "Custom query index mappings must include a 'text' field mapping with an 'analyzer'"
            }
            require(
                queryIndexMappingsByType.all { (type, parameters) ->
                    val allowedParameter = ALLOWED_QUERY_INDEX_MAPPING_PARAMETER_BY_TYPE[type]
                    allowedParameter != null &&
                        parameters.containsKey(allowedParameter) &&
                        parameters.keys.all { it == allowedParameter || isSubFieldParameter(it, allowedParameter) }
                }
            ) {
                "Custom query index mappings are configurable only for 'text' and 'match_only_text' " +
                    "fields ('analyzer') and 'keyword' fields ('normalizer'), each optionally with sub-fields " +
                    "that set the same parameter ('fields.<name>.analyzer' or 'fields.<name>.normalizer')"
            }
        }
    }

    @Throws(IOException::class)
    @Suppress("UNCHECKED_CAST")
    constructor(sin: StreamInput) : this(
        queryIndex = sin.readString(),
        findingsIndex = sin.readString(),
        findingsIndexPattern = sin.readOptionalString(),
        alertsIndex = sin.readString(),
        alertsHistoryIndex = sin.readOptionalString(),
        alertsHistoryIndexPattern = sin.readOptionalString(),
        commentsIndex = sin.readOptionalString(),
        commentsIndexPattern = sin.readOptionalString(),
        queryIndexMappingsByType = sin.readMap() as Map<String, Map<String, String>>,
        findingsEnabled = sin.readOptionalBoolean()
    )

    constructor(
        queryIndex: String,
        findingsIndex: String,
        findingsIndexPattern: String?,
        alertsIndex: String,
        alertsHistoryIndex: String?,
        alertsHistoryIndexPattern: String?,
        queryIndexMappingsByType: Map<String, Map<String, String>>,
        findingsEnabled: Boolean?
    ) : this(
        queryIndex = queryIndex,
        findingsIndex = findingsIndex,
        findingsIndexPattern = findingsIndexPattern,
        alertsIndex = alertsIndex,
        alertsHistoryIndex = alertsHistoryIndex,
        alertsHistoryIndexPattern = alertsHistoryIndexPattern,
        commentsIndex = DEFAULT_COMMENTS_INDEX,
        commentsIndexPattern = DEFAULT_COMMENTS_INDEX_PATTERN,
        queryIndexMappingsByType = queryIndexMappingsByType,
        findingsEnabled = findingsEnabled
    )

    @Suppress("UNCHECKED_CAST")
    fun asTemplateArg(): Map<String, Any?> {
        return mapOf(
            QUERY_INDEX_FIELD to queryIndex,
            FINDINGS_INDEX_FIELD to findingsIndex,
            FINDINGS_INDEX_PATTERN_FIELD to findingsIndexPattern,
            ALERTS_INDEX_FIELD to alertsIndex,
            ALERTS_HISTORY_INDEX_FIELD to alertsHistoryIndex,
            ALERTS_HISTORY_INDEX_PATTERN_FIELD to alertsHistoryIndexPattern,
            COMMENTS_INDEX_FIELD to commentsIndex,
            COMMENTS_INDEX_PATTERN_FIELD to commentsIndexPattern,
            QUERY_INDEX_MAPPINGS_BY_TYPE to queryIndexMappingsByType,
            FINDINGS_ENABLED_FIELD to findingsEnabled
        )
    }

    override fun toXContent(builder: XContentBuilder, params: ToXContent.Params): XContentBuilder {
        builder.startObject()
        builder.field(QUERY_INDEX_FIELD, queryIndex)
        builder.field(FINDINGS_INDEX_FIELD, findingsIndex)
        builder.field(FINDINGS_INDEX_PATTERN_FIELD, findingsIndexPattern)
        builder.field(ALERTS_INDEX_FIELD, alertsIndex)
        builder.field(ALERTS_HISTORY_INDEX_FIELD, alertsHistoryIndex)
        builder.field(ALERTS_HISTORY_INDEX_PATTERN_FIELD, alertsHistoryIndexPattern)
        builder.field(COMMENTS_INDEX_FIELD, commentsIndex)
        builder.field(COMMENTS_INDEX_PATTERN_FIELD, commentsIndexPattern)
        builder.field(QUERY_INDEX_MAPPINGS_BY_TYPE, queryIndexMappingsByType as Map<String, Any>)
        builder.field(FINDINGS_ENABLED_FIELD, findingsEnabled)
        builder.endObject()
        return builder
    }

    companion object {
        /**
         * The mapping parameter each source field type may configure on its query index copy, and on
         * the sub-fields of that copy (see [isSubFieldParameter]).
         *
         * A detector sends this map for every rule field, so a type missing from here is not a
         * rejected option but a failed detector: the `init` block below runs on construction, on
         * [parse] and on the [StreamInput] constructor, so an unlisted type makes creation return
         * HTTP 500 and makes an already-persisted monitor unreadable.
         *
         * `keyword` and `match_only_text` were added as the Wazuh Common Schema moved its string
         * fields onto those types; both chains exist to compare a compiled Sigma query against a
         * whole field value. Security Analytics' `DetectorMonitorConfig.getRuleIndexMappingsByType()`
         * is the caller, and the two have to be changed together.
         */
        @JvmStatic
        val ALLOWED_QUERY_INDEX_MAPPING_PARAMETER_BY_TYPE = mapOf(
            "text" to "analyzer",
            "keyword" to "normalizer",
            "match_only_text" to "analyzer"
        )

        /** Prefix of a query index mapping parameter that configures a sub-field instead of the field. */
        const val QUERY_INDEX_SUB_FIELD_PREFIX = "fields."

        private val SUB_FIELD_PARAMETER = Regex("""^fields\.([a-z][a-z0-9_]*)\.([a-z_]+)$""")

        /**
         * Whether [key] configures [parameter] on a sub-field: `fields.<name>.<parameter>`.
         *
         * A sub-field is a second form of the same source field in the query index, a multi-field
         * that indexes the same value with another analysis. Security Analytics uses one to keep a
         * case-preserving form next to the lowercased one that rules match by default.
         */
        @JvmStatic
        fun isSubFieldParameter(key: String, parameter: String): Boolean =
            SUB_FIELD_PARAMETER.matchEntire(key)?.groupValues?.get(2) == parameter

        /**
         * The sub-fields that [parameters] configure, by sub-field name, each with the parameters
         * set on it: `{"fields.cased.normalizer": "n"}` gives `{"cased": {"normalizer": "n"}}`.
         */
        @JvmStatic
        fun subFieldParameters(parameters: Map<String, String>): Map<String, Map<String, String>> {
            val subFields = linkedMapOf<String, MutableMap<String, String>>()
            parameters.forEach { (key, value) ->
                SUB_FIELD_PARAMETER.matchEntire(key)?.let {
                    subFields.getOrPut(it.groupValues[1]) { linkedMapOf() }[it.groupValues[2]] = value
                }
            }
            return subFields
        }

        /** The parameters of [parameters] that apply to the field itself, without the sub-fields. */
        @JvmStatic
        fun fieldParameters(parameters: Map<String, String>): Map<String, String> =
            parameters.filterKeys { !it.startsWith(QUERY_INDEX_SUB_FIELD_PREFIX) }

        const val QUERY_INDEX_FIELD = "query_index"
        const val FINDINGS_INDEX_FIELD = "findings_index"
        const val FINDINGS_INDEX_PATTERN_FIELD = "findings_index_pattern"
        const val ALERTS_INDEX_FIELD = "alerts_index"
        const val ALERTS_HISTORY_INDEX_FIELD = "alerts_history_index"
        const val ALERTS_HISTORY_INDEX_PATTERN_FIELD = "alerts_history_index_pattern"
        const val COMMENTS_INDEX_FIELD = "comments_index"
        const val COMMENTS_INDEX_PATTERN_FIELD = "comments_index_pattern"
        const val QUERY_INDEX_MAPPINGS_BY_TYPE = "query_index_mappings_by_type"
        const val FINDINGS_ENABLED_FIELD = "findings_enabled"

        const val DEFAULT_COMMENTS_INDEX = ".opensearch-alerting-comments-history-write"
        const val DEFAULT_COMMENTS_INDEX_PATTERN = "<.opensearch-alerting-comments-history-{now/d}-1>"

        @JvmStatic
        @Throws(IOException::class)
        @Suppress("UNCHECKED_CAST")
        fun parse(xcp: XContentParser): DataSources {
            var queryIndex = ""
            var findingsIndex = ""
            var findingsIndexPattern = ""
            var alertsIndex = ""
            var alertsHistoryIndex = ""
            var alertsHistoryIndexPattern = ""
            var commentsIndex = ""
            var commentsIndexPattern = ""
            var queryIndexMappingsByType: Map<String, Map<String, String>> = mapOf()
            var findingsEnabled = false

            XContentParserUtils.ensureExpectedToken(XContentParser.Token.START_OBJECT, xcp.currentToken(), xcp)
            while (xcp.nextToken() != XContentParser.Token.END_OBJECT) {
                val fieldName = xcp.currentName()
                xcp.nextToken()

                when (fieldName) {
                    QUERY_INDEX_FIELD -> queryIndex = xcp.text()
                    FINDINGS_INDEX_FIELD -> findingsIndex = xcp.text()
                    FINDINGS_INDEX_PATTERN_FIELD -> findingsIndexPattern = xcp.text()
                    ALERTS_INDEX_FIELD -> alertsIndex = xcp.text()
                    ALERTS_HISTORY_INDEX_FIELD -> alertsHistoryIndex = xcp.text()
                    ALERTS_HISTORY_INDEX_PATTERN_FIELD -> alertsHistoryIndexPattern = xcp.text()
                    COMMENTS_INDEX_FIELD -> commentsIndex = xcp.text()
                    COMMENTS_INDEX_PATTERN_FIELD -> commentsIndexPattern = xcp.text()
                    QUERY_INDEX_MAPPINGS_BY_TYPE -> queryIndexMappingsByType = xcp.map() as Map<String, Map<String, String>>
                    FINDINGS_ENABLED_FIELD -> findingsEnabled = xcp.booleanValue()
                }
            }
            return DataSources(
                queryIndex = queryIndex,
                findingsIndex = findingsIndex,
                findingsIndexPattern = findingsIndexPattern,
                alertsIndex = alertsIndex,
                alertsHistoryIndex = alertsHistoryIndex,
                alertsHistoryIndexPattern = alertsHistoryIndexPattern,
                commentsIndex = commentsIndex,
                commentsIndexPattern = commentsIndexPattern,
                queryIndexMappingsByType = queryIndexMappingsByType,
                findingsEnabled = findingsEnabled
            )
        }
    }

    @Throws(IOException::class)
    override fun writeTo(out: StreamOutput) {
        out.writeString(queryIndex)
        out.writeString(findingsIndex)
        out.writeOptionalString(findingsIndexPattern)
        out.writeString(alertsIndex)
        out.writeOptionalString(alertsHistoryIndex)
        out.writeOptionalString(alertsHistoryIndexPattern)
        out.writeOptionalString(commentsIndex)
        out.writeOptionalString(commentsIndexPattern)
        out.writeMap(queryIndexMappingsByType as Map<String, Any>)
        out.writeOptionalBoolean(findingsEnabled)
    }
}
