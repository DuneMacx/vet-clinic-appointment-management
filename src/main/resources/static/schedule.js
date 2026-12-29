"use strict";
const byId = id => document.getElementById(id);
const date = byId("date"), pet = byId("pet"), vet = byId("vet"), submit = byId("submit");
let selected = "", generation = 0, setup, saving = false;

function notice(message = "", error = false) {
  byId("notice").textContent = message;
  byId("notice").className = error ? "error" : "";
}

async function request(path, options = {}) {
  const response = await fetch("api/appointments" + path, { cache: "no-store", ...options });
  if (!response.ok) {
    const info = await response.json().catch(() => ({}));
    throw new Error(info.detail || "Could not complete the request. Please refresh and try again.");
  }
  return response.status === 204 ? null : response.json();
}

function element(tag, text, className = "") {
  const node = document.createElement(tag);
  node.textContent = text;
  node.className = className;
  return node;
}

function showSlots(slots) {
  const grid = byId("slots");
  grid.replaceChildren();
  for (const slot of slots) {
    const button = element("button", slot.time);
    button.type = "button";
    button.disabled = slot.status !== "Available";
    button.title = slot.status;
    button.setAttribute("aria-label", slot.time + " " + slot.status);
    button.setAttribute("aria-pressed", "false");
    button.onclick = () => {
      if (saving) return;
      for (const item of grid.children) item.setAttribute("aria-pressed", String(item === button));
      selected = slot.time;
      submit.disabled = false;
      submit.textContent = "Book at " + selected;
    };
    grid.append(button);
  }
  byId("slotHint").textContent = slots.some(slot => slot.status === "Available") ?
    "Visits last 30 minutes." : "No times left on this day. Choose another date or vet.";
}

function showDate() {
  const title = date.value ? new Date(date.value + "T00:00").toLocaleDateString("en-GB",
    {weekday:"long", day:"numeric", month:"long"}) : "Schedule";
  byId("dayTitle").textContent = title.replace(",", "");
}

function showVisit(visit) {
  const row = element("div", "", "visit");
  const vetName = element("span", "Dr. " + visit.vet);
  if (visit.reminder !== "off") vetName.append(element("small", "Reminder " + visit.reminder));
  row.append(element("strong", visit.pet), vetName);
  if (visit.upcoming) {
    const cancel = element("button", "Cancel");
    cancel.type = "button";
    cancel.setAttribute("aria-label", "Cancel " + visit.pet + " at " + visit.time);
    cancel.onclick = () => {
      if (saving) return;
      const dialog = byId("confirm");
      byId("summary").textContent = visit.pet + " with Dr. " + visit.vet + ", " +
        byId("dayTitle").textContent + " at " + visit.time + ".";
      dialog.returnValue = "keep";
      dialog.onclose = () => {
        if (dialog.returnValue === "cancel") save("/" + visit.id, {method:"DELETE"}, "Visit cancelled.");
      };
      dialog.showModal();
    };
    row.append(cancel);
  }
  return row;
}

function showSchedule(slots, visits) {
  const list = byId("list");
  list.replaceChildren();
  byId("count").textContent = !visits.length ? "No visits booked" :
    visits.length + (visits.length === 1 ? " visit booked" : " visits booked");
  // One ruled line per start time, including the free ones.
  const times = new Set([...slots.map(slot => slot.time), ...visits.map(visit => visit.time)]);
  for (const time of [...times].sort()) {
    const booked = visits.filter(visit => visit.time === time);
    const line = element("div", "", booked.length ? "line taken" : "line");
    const entries = element("div", "");
    entries.append(...booked.map(showVisit));
    line.append(element("time", time), entries);
    list.append(line);
  }
  if (!visits.length) {
    const empty = element("p", "Book a visit and it will appear here.");
    empty.id = "emptyDay";
    list.append(empty);
  }
}

async function refresh(clear = true) {
  const version = ++generation;
  if (clear) notice();
  selected = "";
  submit.textContent = "Choose a time";
  submit.disabled = true;
  byId("slots").replaceChildren();
  byId("list").replaceChildren();
  byId("count").textContent = "";
  showDate();
  if (!date.value || !pet.value || !vet.value) return;
  const query = new URLSearchParams({date:date.value, petId:pet.value, vetId:vet.value});
  try {
    const [slots, schedule] = await Promise.all([request("/slots?" + query), request("?date=" + date.value)]);
    if (version !== generation) return;
    showSlots(slots);
    showSchedule(slots, schedule);
  } catch (error) {
    if (version === generation) notice(error.message, true);
  }
}

async function save(path, options, text) {
  if (saving) return;
  saving = true;
  for (const field of [date, pet, vet, submit, byId("refresh")]) field.disabled = true;
  try {
    await request(path, options);
    notice(text);
    byId("email").value = "";
  } catch (error) {
    notice(error.message, true);
  } finally {
    await refresh(false);
    saving = false;
    for (const field of [date, pet, vet, byId("refresh")]) field.disabled = false;
  }
}

byId("book").onsubmit = event => {
  event.preventDefault();
  if (!selected || saving) return;
  const booking = {date:date.value, time:selected, petId:Number(pet.value), vetId:Number(vet.value),
    email:setup.reminders ? byId("email").value.trim() || null : null};
  save("", {method:"POST", headers:{"Content-Type":"application/json"}, body:JSON.stringify(booking)},
    "Visit booked for " + byId("dayTitle").textContent + " at " + selected + ".");
};

async function init() {
  try {
    setup = await request("/options");
    byId("zone").textContent = "Open daily from 09:00 to 17:00, " + setup.zone.replace("_", " ") + " time.";
    byId("emailRow").hidden = !setup.reminders;
    for (const item of setup.vets) vet.add(new Option("Dr. " + item.label, item.id));
    for (const item of setup.pets) pet.add(new Option(item.label.replace(" · ", ", "), item.id));
    date.value = setup.today;
    for (const field of [date, pet, vet]) {
      field.disabled = false;
      field.onchange = () => {
        if (field === pet) byId("email").value = "";
        refresh();
      };
    }
    await refresh();
  } catch (error) {
    notice(error.message, true);
  }
}
byId("refresh").onclick = () => setup ? refresh() : init();
init();
