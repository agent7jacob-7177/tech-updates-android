// Row descriptions are "title · domain · N points · N comments". Keeps the title just copied as
// output.<NAME>, escaped because Maestro reads text selectors as regular expressions.
// An empty title would turn into a selector that matches anything.
if (!maestro.copiedText) throw new Error('No text copied for ' + NAME);
var title = maestro.copiedText.split(' · ')[0];
output[NAME] = title.replace(/[.*+?^$(){}|\[\]\\]/g, '\\$&') + '.*';
