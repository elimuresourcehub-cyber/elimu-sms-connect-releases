import { createClient } from "https://esm.sh/@supabase/supabase-js@2.120.1";

const SUPABASE_URL = "https://lrdpkvfkfbggpoivuujz.supabase.co";
const SUPABASE_PUBLISHABLE_KEY = "sb_publishable_FEmnZnORmFdfx4ShHkQQXA_bufs1BDs";
const supabase = createClient(SUPABASE_URL, SUPABASE_PUBLISHABLE_KEY, {
  auth: { flowType: "pkce", autoRefreshToken: true, persistSession: true, detectSessionInUrl: true }
});

const form = document.querySelector("#login-form");
const email = document.querySelector("#email");
const password = document.querySelector("#password");
const submit = document.querySelector("#submit");
const status = document.querySelector("#status");
const panel = document.querySelector("#panel");
const identity = document.querySelector("#identity");
const devices = document.querySelector("#devices");
const logout = document.querySelector("#logout");

function say(message, isError=false) {
  status.textContent = message;
  status.style.color = isError ? "#a32121" : "#53617e";
}
function showSignedOut() {
  panel.style.display = "none";
  form.style.display = "block";
  password.value = "";
}
async function verifyAdministrator(user) {
  // Server-side SECURITY DEFINER RPC validates auth.uid() against owner/admin registry.
  const { data, error } = await supabase.rpc("sms_admin_list_devices");
  if (error) throw new Error("This account is not an approved SMS administrator, or administrator verification is unavailable.");
  form.style.display = "none";
  panel.style.display = "block";
  identity.textContent = "Signed in as " + (user.email || "approved administrator");
  devices.replaceChildren();
  const list = Array.isArray(data) ? data : [];
  if (!list.length) {
    const empty = document.createElement("p");
    empty.textContent = "No sender devices are paired yet.";
    devices.append(empty);
  } else {
    for (const item of list) {
      const line = document.createElement("div");
      line.className = "device";
      const name = document.createElement("strong");
      name.textContent = String(item.device_name || "Sender device");
      const detail = document.createElement("div");
      detail.textContent = [item.platform, item.carrier_label, item.status].filter(Boolean).map(String).join(" · ");
      line.append(name, detail);
      devices.append(line);
    }
  }
  say("Administrator identity and role verified by the server.");
}

form.addEventListener("submit", async (event) => {
  event.preventDefault();
  submit.disabled = true;
  say("Checking your sign-in…");
  try {
    const { data, error } = await supabase.auth.signInWithPassword({
      email: email.value.trim(),
      password: password.value
    });
    if (error || !data.user) throw new Error("Sign in failed. Check your details or contact the ELIMU owner.");
    await verifyAdministrator(data.user);
  } catch (error) {
    await supabase.auth.signOut().catch(() => {});
    showSignedOut();
    say(error instanceof Error ? error.message : "Sign in could not be completed.", true);
  } finally {
    submit.disabled = false;
  }
});

logout.addEventListener("click", async () => {
  await supabase.auth.signOut();
  showSignedOut();
  say("You have signed out.");
});

(async () => {
  try {
    const { data: { session } } = await supabase.auth.getSession();
    if (!session) return;
    const { data: { user }, error } = await supabase.auth.getUser();
    if (error || !user) throw new Error("Session expired. Please sign in again.");
    await verifyAdministrator(user);
  } catch (error) {
    await supabase.auth.signOut().catch(() => {});
    showSignedOut();
    say(error instanceof Error ? error.message : "Please sign in again.", true);
  }
})();