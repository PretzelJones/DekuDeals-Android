document.addEventListener('DOMContentLoaded', function () {
  var tag = document.getElementById('price_history_data');
  if (!tag) return;
  try {
    var history = JSON.parse(tag.textContent), rows = history.data;
    if (!Array.isArray(rows) || rows.length < 60) return;
    var prices = rows.map(function (row) { return JSON.stringify(row.slice(1)); }), kept = 0;
    history.data = rows.filter(function (row, i) {
      var keep = i === 0 || i === rows.length - 1 || prices[i] !== prices[i - 1] || prices[i] !== prices[i + 1] || i - kept >= 30;
      if (keep) kept = i;
      return keep;
    });
    tag.textContent = JSON.stringify(history);
  } catch (e) {}
});
