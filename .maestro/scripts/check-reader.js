// R5, R8: tells a reader service that gave no text for any story apart from stories that just did not fit.
if (output.anyText !== 'yes') throw new Error('reader service refused every story');
