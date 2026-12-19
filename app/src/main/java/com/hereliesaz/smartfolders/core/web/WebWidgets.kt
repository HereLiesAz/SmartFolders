package com.hereliesaz.smartfolders.core.web

import com.hereliesaz.smartfolders.core.FolderItem
import org.json.JSONObject

object WebWidgets {
    /** https only: Android blocks cleartext traffic for this app (and its WebViews), so http sites could never load. */
    private val schemes = setOf("https")

    /** https and not a loopback/link-local host. */
    fun isAllowedUrl(url: String): Boolean = runCatching {
        val u = java.net.URI(url.trim())
        u.scheme?.lowercase() in schemes && !u.host.isNullOrEmpty() && HostPolicy.isAllowedHost(u.host)
    }.getOrDefault(false)

    fun fullSite(widgetId: String, url: String, title: String): FolderItem.Web = build(widgetId, url, title, emptyList())

    /** Only the suggestions the user ticked become selectors. Empty selection = full site. */
    fun fromSelection(widgetId: String, url: String, title: String, chosen: List<ElementSuggestion>): FolderItem.Web =
        build(widgetId, url, title, chosen.map { it.selector }.distinct())

    private fun build(id: String, url: String, title: String, selectors: List<String>): FolderItem.Web {
        require(isAllowedUrl(url)) { "Only https URLs to non-local hosts are allowed" }
        return FolderItem.Web(id, url, title, selectors)
    }

    /**
     * JS for the WebView: keeps only the selected elements (and their ancestors) visible.
     * If no selector matches (page changed), it leaves the page untouched rather than blanking it.
     */
    fun isolationScript(selectors: List<String>): String {
        if (selectors.isEmpty()) return ""
        val list = org.json.JSONArray(selectors).toString()
        return """(function(){var s=$list,keep=new Set(),hits=[];
s.forEach(function(q){try{document.querySelectorAll(q).forEach(function(e){hits.push(e)})}catch(x){}});
if(!hits.length)return;
hits.forEach(function(e){for(var n=e;n;n=n.parentElement)keep.add(n)});
var st=document.createElement('style');st.textContent='[data-sf-hide]{display:none!important}';document.head.appendChild(st);
keep.forEach(function(n){if(!n.parentElement)return;Array.from(n.parentElement.children).forEach(function(c){
if(!keep.has(c)&&c.tagName!=='STYLE'&&c.tagName!=='SCRIPT')c.setAttribute('data-sf-hide','1')})});})();"""
    }
}
