// A Hacker News row reads "title · domain · N points · N comments". Keeps the title and the domain of the row
// just copied, plain and escaped (Maestro reads text selectors as regular expressions).
if (!maestro.copiedText) throw new Error('No text copied');
var parts = maestro.copiedText.split(' · ');
var escape = function (text) { return text.replace(/[.*+?^$(){}|\[\]\\]/g, '\\$&'); };
output.site = parts[parts.length - 3];
output.sitePattern = escape(output.site);
output.hiddenTitle = escape(parts.slice(0, parts.length - 3).join(' · ')) + '.*';
