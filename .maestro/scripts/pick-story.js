// R8: a row's description is "title · domain · N points · N comments". Takes the row if it links to a site the reader
// can read, else moves to the next one. The title is escaped as in remember-title.js.
if (!maestro.copiedText) throw new Error('No text copied for ' + NAME);
var readable = /^(?!.*· (news\.ycombinator|twitter|x|nytimes|wsj|bloomberg)\.com ·).* · .* · [0-9]+ points · [0-9]+ comments/;
if (readable.test(maestro.copiedText)) {
    var title = maestro.copiedText.split(' · ')[0];
    output[NAME] = title.replace(/[.*+?^$(){}|\[\]\\]/g, '\\$&') + '.*';
    output.found = 'yes';
} else {
    output.row = output.row + 1;
}
