package cv.irogram.android;
import java.lang.reflect.*;
import java.util.*;
import org.json.*;
import android.os.Build;
public final class Bridge {
 static Object field(Object v,String key){if(v==null)return null;try{return v.getClass().getField(key).get(v);}catch(Exception ignored){return null;}}
 static String type(Object v){
  if(v!=null){
   String cls=v.getClass().getSimpleName();
   if(cls.contains("Privacy")||cls.contains("ChatReactions")||cls.contains("InputPeer")){
    try{for(Field f:v.getClass().getFields())if(Modifier.isStatic(f.getModifiers())&&f.getType().isInstance(v)&&f.get(null)==v)return f.getName().toLowerCase(Locale.ROOT);}catch(Exception ignored){}
   }
  }return v==null?"":v.getClass().getSimpleName().toLowerCase(Locale.ROOT);}
 static long number(Object o,String name){Object v=field(o,name);return v instanceof Number?((Number)v).longValue():0;}
 static List<?> list(Object a){return a instanceof List?(List<?>)a:Collections.emptyList();}
 static void peer(JSONObject j,Object p)throws Exception{
  if(type(p).contains("self"))j.put("self",true);
  else if(number(p,"channel_id")>0)j.put("room",number(p,"channel_id"));
  else if(number(p,"chat_id")>0)j.put("room",number(p,"chat_id"));
  else if(number(p,"user_id")>0)j.put("peer",number(p,"user_id"));
 }
 public static boolean enrich(Object m,JSONObject j,String name,Object transport)throws Exception{
  if(name.equals("account.getGlobalPrivacySettings")||name.equals("help.getInviteText"))return true;
  if(name.equals("account.setGlobalPrivacySettings")){
   Object obj=field(m,"settings");int bits=0;
   String[] fields={"archive_and_mute_new_noncontact_peers","keep_archived_unmuted","keep_archived_folders","hide_read_marks","new_noncontact_peers_require_premium"};
   for(int n=0;n<fields.length;n++)if(Boolean.TRUE.equals(field(obj,fields[n])))bits|=1<<n;
   if(Boolean.TRUE.equals(field(obj,"display_gifts_button")))bits|=128;
   j.put("privacyFlags",bits);return true;
  }
  if(name.equals("channels.checkUsername")||name.equals("channels.updateUsername")){
   peer(j,field(m,"channel"));j.put("name",field(m,"username"));return true;
  }
  if(name.equals("messages.getMessagesViews")){
   peer(j,field(m,"peer"));j.put("ids",new JSONArray(list(field(m,"id")))).put("increment",field(m,"increment"));return true;
  }
  if(name.equals("messages.readHistory")||name.equals("channels.readHistory")){
   peer(j,field(m,"peer"));peer(j,field(m,"channel"));j.put("max",number(m,"max_id"));return true;
  }
  if(name.equals("contacts.resolvePhone")){j.put("phone",normalize(String.valueOf(field(m,"phone"))));return true;}
  if(name.equals("contacts.importContacts")){
   JSONArray a=new JSONArray();
   for(Object c:list(field(m,"contacts")))a.put(new JSONObject().put("phone",normalize(String.valueOf(field(c,"phone")))).put("client",String.valueOf(field(c,"client_id"))));
   j.put("contacts",a);return true;
  }
  if(name.equals("channels.editBanned")||name.equals("messages.deleteChatUser")){
   peer(j,field(m,"channel"));if(number(m,"chat_id")>0)j.put("room",number(m,"chat_id"));
   Object rights=field(m,"banned_rights");
   j.put("target",number(field(m,name.startsWith("channels")?"participant":"user_id"),"user_id")).put("rights",number(rights,"flags")).put("kick",Boolean.TRUE.equals(field(rights,"view_messages"))||(number(rights,"flags")&1)!=0).put("until",number(rights,"until_date"));return true;
  }
  if(name.equals("messages.sendMedia")||name.equals("messages.uploadMedia")){
   for(Object a:list(field(field(m,"media"),"attributes")))if(Boolean.TRUE.equals(field(a,"round_message")))j.put("round",true);
  }
  if(name.contains("BusinessChatLink")){
   Object link=field(m,"link");
   j.put("slug",field(m,"slug")).put("message",field(link,"message")).put("title",field(link,"title"));return true;
  }
  if(name.equals("account.updateBusinessIntro")){
   Object intro=field(m,"intro");j.put("clear",intro==null).put("title",field(intro,"title")).put("description",field(intro,"description"));return true;
  }
  if(name.equals("account.updateBusinessLocation")){
   Object geo=field(m,"geo_point");Object address=field(m,"address");
   j.put("clear",address==null).put("address",address).put("lat",field(geo,"lat")).put("lng",field(geo,"_long"));return true;
  }
  if(name.equals("account.updateBusinessWorkHours")){
   Object hours=field(m,"business_work_hours");JSONArray periods=new JSONArray();
   for(Object v:list(field(hours,"weekly_open")))periods.put(new JSONArray().put(number(v,"start_minute")).put(number(v,"end_minute")));
   j.put("clear",hours==null).put("tz",field(hours,"timezone_id")).put("weekly",periods);return true;
  }
  if(name.equals("channels.getParticipants")){
   Object part=field(m,"filter");j.put("partFilter",type(part)).put("q",field(part,"q"));return false;
  }
  if(name.equals("messages.sendMessage")||name.equals("messages.sendMedia")){
   Object q=field(m,"quick_reply_shortcut");
   if(q!=null){
    peer(j,field(m,"peer"));j.put("quick",true).put("shortcut_id",number(q,"shortcut_id")).put("shortcut",field(q,"shortcut")).put("random_id",String.valueOf(field(m,"random_id"))).put("body",field(m,"message"));return true;
   }
  }
  if(name.equals("messages.getStickers")){j.put("emoticon",field(m,"emoticon"));return true;}
  if(name.equals("messages.getEmojiStickers")||name.equals("messages.getFeaturedEmojiStickers")||name.equals("messages.getFeaturedStickers")||name.equals("messages.getEmojiGroups")||name.equals("messages.getEmojiStickerGroups")||name.equals("messages.clearRecentStickers")||name.equals("help.getTimezonesList"))return true;
  if(name.equals("stories.togglePinned"))j.put("pinned",field(m,"pinned"));
  if(name.contains("QuickRepl")){
   j.put("shortcut_id",number(m,"shortcut_id")).put("shortcut",field(m,"shortcut")).put("order",new JSONArray(list(field(m,"order"))));
  }
  if(name.equals("account.resetNotifySettings"))return true;
  if(name.equals("account.updateNotifySettings")||name.equals("account.getNotifySettings")){
   Object input=field(m,"peer"),prefs=field(m,"settings");
   String group=type(input);
   peer(j,field(input,"peer"));
   j.put("notifyKey",group.endsWith("users")?"users":group.endsWith("chats")?"groups":group.endsWith("broadcasts")?"channels":"unknown");
   if(prefs!=null){
    long flags=number(prefs,"flags");
    if((flags&4)!=0)j.put("mute",number(prefs,"mute_until"));
    String[] keys={"show_previews","silent","stories_muted","stories_hide_sender"},out={"preview","silent","stories","hide"};
    for(int k=0;k<keys.length;k++)if((flags&(k<2?1<<k:1<<(k+4)))!=0){
     Object v=field(prefs,keys[k]);if(v!=null)j.put(out[k],Boolean.TRUE.equals(v)||type(v).endsWith("booltrue"));
    }
   }
   return true;
  }
  if(name.equals("iro.poll"))return false;
  if(name.equals("messages.composeMessageWithAI")){
   Object tone=field(m,"tone");Object t=field(tone,"tone");
   j.put("input",field(field(m,"text"),"text")).put("lang",field(m,"translate_to_lang")).put("tone",t==null?field(tone,"slug"):t).put("emojify",field(m,"emojify"));return true;
  }
  if(name.equals("messages.sendMedia")&&type(field(m,"media")).contains("mediastory")){
   Object media=field(m,"media");Object p=field(media,"peer");
   peer(j,field(m,"peer"));j.put("random_id",String.valueOf(field(m,"random_id"))).put("story",new JSONObject().put("self",type(p).contains("self")).put("owner",number(p,"user_id")).put("id",number(media,"id"))).put("body",field(m,"message"));return true;
  }
  if(name.equals("messages.sendMedia")){
   Object media=field(m,"media");String t=type(media);
   if(t.contains("mediacontact")||t.contains("mediageo")||t.contains("mediavenue")){
    peer(j,field(m,"peer"));j.put("random_id",String.valueOf(field(m,"random_id"))).put("reply",number(field(m,"reply_to"),"reply_to_msg_id"));
    Object geo=field(media,"geo_point");
    if(geo!=null)j.put("point",new JSONObject().put("lat",field(geo,"lat")).put("lng",field(geo,"_long")));
    else j.put("contact",new JSONObject().put("phone",field(media,"phone_number")).put("first",field(media,"first_name")).put("last",field(media,"last_name")));
    return true;
   }
  }
  if(name.equals("messages.getStickerSet")){Object set=field(m,"stickerset");j.put("setid",number(set,"id")).put("shortname",field(set,"short_name"));return true;}
  if(name.equals("messages.viewSponsoredMessage")||name.equals("messages.clickSponsoredMessage")){Object v=field(m,"random_id");if(v instanceof byte[])j.put("ad",new String((byte[])v,"UTF-8"));return true;}
  if(name.equals("messages.getCommonChats"))j.put("peer",number(field(m,"user_id"),"user_id"));
  if(name.equals("messages.editMessage")){peer(j,field(m,"peer"));j.put("id",number(m,"id")).put("message",field(m,"message")).put("schedule_date",number(m,"schedule_date"));return true;}
  if(name.equals("messages.sendVote")||name.equals("messages.getPollResults"))j.put("msg_id",number(m,"msg_id"));
  if(name.equals("messages.getSponsoredMessages")){peer(j,field(m,"peer"));return true;}
  if(name.equals("messages.search"))j.put("filterType",type(field(m,"filter")));
  if(name.equals("messages.setChatAvailableReactions")){
   Object r=field(m,"available_reactions");j.put("mode",type(r));JSONArray opts=new JSONArray();
   for(Object v:list(field(r,"reactions")))if(field(v,"emoticon")!=null)opts.put(field(v,"emoticon"));j.put("allowed",opts);
  }
  if(name.equals("account.updateBirthday")){
   Object d=field(m,"birthday");if(d!=null)j.put("birthday",new JSONObject().put("day",number(d,"day")).put("month",number(d,"month")).put("year",number(d,"year")));
  }
  if(name.equals("account.toggleSponsoredMessages"))j.put("enabled",field(m,"enabled"));
  if(name.equals("messages.migrateChat"))j.put("room",number(m,"chat_id"));
  if(name.equals("messages.editChatDefaultBannedRights"))j.put("rights",number(field(m,"banned_rights"),"flags"));
  if(name.equals("messages.getSearchCounters")){JSONArray filters=new JSONArray();for(Object v:list(field(m,"filters")))filters.put(type(v));j.put("filters",filters);}
  if(name.equals("messages.sendMedia")&&type(field(m,"media")).contains("inputmediapoll")){
   Object a=field(m,"media"),o=field(a,"poll");
   JSONArray options=new JSONArray();
   for(Object answer:list(field(o,"answers")))options.put(field(field(answer,"text"),"text"));
   peer(j,field(m,"peer"));
   j.put("random_id",String.valueOf(field(m,"random_id"))).put("poll",new JSONObject().put("title",field(field(o,"question"),"text")).put("items",options).put("quiz",field(o,"quiz")).put("multi",field(o,"multiple_choice")).put("correct",new JSONArray(list(field(a,"correct_answers")))));
   return true;
  }
  if(name.equals("messages.sendMessage")||name.equals("messages.sendMedia")){
   j.put("reply",number(field(m,"reply_to"),"reply_to_msg_id")).put("schedule_date",number(m,"schedule_date"));return false;
  }
  switch(name){
case "help.getCountriesList": case "premium.getBoostsStatus": case "account.toggleSponsoredMessages": case "account.updateBirthday": case "messages.setChatAvailableReactions": case "messages.migrateChat": case "messages.getSearchCounters": case "messages.editChatDefaultBannedRights": case "messages.getAvailableReactions": case "messages.getTopReactions": case "messages.getRecentReactions": case "messages.getDefaultTagReactions": case "messages.getCommonChats": case "contacts.getBirthdays": case "channels.getChannelRecommendations": case "account.getBusinessChatLinks": case "account.getConnectedBots": case "messages.getQuickReplies": case "messages.getAllStickers":
   case "channels.getGroupsForDiscussion":case "channels.setDiscussionGroup":
   case "messages.getDiscussionMessage":case "messages.readDiscussion":case "messages.getReplies":
   case "messages.getScheduledMessages":case "messages.sendScheduledMessages":
   case "messages.getMessageReactionsList":case "messages.getMessagesReactions":
   case "messages.getSavedGifs":case "messages.saveGif":case "messages.getFavedStickers":case "messages.faveSticker":
   case "account.updateStatus":case "contacts.getStatuses":case "messages.getCustomEmojiDocuments":
   case "messages.getRecentStickers":case "messages.saveRecentSticker":
   case "messages.sendVote":case "messages.getPollResults":case "messages.editChatAdmin":case "channels.editAdmin":
   case "account.getPrivacy":case "account.setPrivacy":case "stories.getAllStories":case "stories.canSendStory":case "stories.getPeerStories":case "stories.getAllReadPeerStories":
   case "messages.checkQuickReplyShortcut":case "messages.reorderQuickReplies":case "messages.editQuickReplyShortcut":case "messages.deleteQuickReplyShortcut":case "messages.getQuickReplyMessages":case "messages.sendQuickReplyMessages":case "messages.deleteQuickReplyMessages":case "stories.togglePinned":case "stories.editStory":case "stories.sendStory":case "stories.getStoriesByID":case "stories.deleteStories":case "stories.incrementStoryViews":
   case "stories.getStoryViewsList":case "stories.getStoriesViews":case "stories.sendReaction":case "stories.readStories":
   case "stories.getPinnedStories":case "stories.getStoriesArchive":case "account.getAuthorizations":case "account.resetAuthorization":
   case "auth.resetAuthorizations":case "contacts.block":case "contacts.unblock":case "contacts.getBlocked":case "account.reportPeer":
   case "messages.report":case "messages.search":case "messages.searchGlobal":case "messages.editMessage":case "messages.sendReaction":
   case "messages.deleteMessages":case "channels.deleteMessages":case "messages.updatePinnedMessage":case "messages.forwardMessages":
   case "messages.getScheduledHistory":case "messages.deleteScheduledMessages":case "messages.setTyping":
   case "messages.getDialogFilters":case "messages.updateDialogFilter":
   case "payments.getPremiumGiftCodeOptions":case "payments.getStarGifts":case "payments.getStarsStatus":case "payments.checkCanSendGift":break;
   default:return false;
  }
  if(name.equals("account.getAuthorizations"))j.put("device",Build.MANUFACTURER+" "+Build.MODEL);
  if(name.equals("channels.editAdmin")||name.equals("messages.editChatAdmin")){
   long chat=number(m,"chat_id");if(chat>0)j.put("room",chat);
   j.put("target",number(field(m,"user_id"),"user_id"));
   Object rights=field(m,"admin_rights");
   int mask=Boolean.TRUE.equals(field(m,"is_admin"))?161:0;if(Boolean.TRUE.equals(field(rights,"ban_users")))mask|=16;
   if(Boolean.TRUE.equals(field(rights,"change_info")))mask|=1;
   if(Boolean.TRUE.equals(field(rights,"post_messages")))mask|=2;
   if(Boolean.TRUE.equals(field(rights,"invite_users")))mask|=32;
   if(Boolean.TRUE.equals(field(rights,"pin_messages")))mask|=128;
   if(Boolean.TRUE.equals(field(rights,"edit_messages")))mask|=4;
   if(Boolean.TRUE.equals(field(rights,"delete_messages")))mask|=8;
   j.put("rights",mask);
  }
  if(name.equals("messages.sendVote")){
   JSONArray opts=new JSONArray();
   for(Object a:list(field(m,"options")))opts.put(Integer.parseInt(new String((byte[])a,"UTF-8")));
   j.put("options",opts);
  }
  if(name.endsWith("Privacy")){
   String privacy=type(field(m,"key"));String key=privacy.endsWith("statustimestamp")?"status":"unsupported";
   for(String item:new String[]{"birthday","chatinvite","about","profilephoto","phonecall","phonep2p","forwards","phonenumber","addedbyphone","voicemessages","stargiftsautosave","nopaidmessages","savedmusic"})if(privacy.endsWith(item))key=item;
   j.put("key",key);
   List<?> a=list(field(m,"rules"));String rule=a.size()==1?type(a.get(0)):"";
   j.put("mode",rule.endsWith("disallowall")?"none":rule.endsWith("allowcontacts")?"contacts":rule.endsWith("allowall")?"all":"unsupported");
  }
  Object id=field(m,"id");
  j.put("broadcast",number(field(m,"broadcast"),"channel_id")).put("group",number(field(m,"group"),"channel_id"));
  j.put("ref",number(id,"id")).put("offline",field(m,"offline")).put("remove",Boolean.TRUE.equals(field(m,"unsave"))||Boolean.TRUE.equals(field(m,"unfave")));
  if(name.equals("messages.getCustomEmojiDocuments"))j.put("ids",new JSONArray(list(field(m,"document_id"))));
  if(id instanceof List)j.put("ids",new JSONArray((List<?>)id));
  else if(id instanceof Number)j.put("id",id);else peer(j,id);
  peer(j,field(m,"peer"));peer(j,field(m,"channel"));peer(j,field(m,"to_peer"));
  for(String k:new String[]{"q","message","max_id","offset_id","limit","story_id","caption","hidden","next","unpin","msg_id","hash","gift_id"})j.put(k,field(m,k));
  Object rnd=field(m,"random_id");
  if(rnd instanceof List){JSONArray a=new JSONArray();for(Object x:list(rnd))a.put(String.valueOf(x));j.put("randoms",a);}
  else if(rnd!=null)j.put("random_id",String.valueOf(rnd));
  if(name.equals("stories.sendStory")||name.equals("stories.editStory")){
   List<?> rules=list(field(m,"privacy_rules"));
   String vis=rules.size()==1?type(rules.get(0)):"";
   if(!rules.isEmpty())j.put("visibility",vis.endsWith("allowall")?"all":vis.endsWith("allowcontacts")?"contacts":"unsupported");
   Object media=field(m,"media");
   if(media!=null)for(Method f:transport.getClass().getDeclaredMethods())if(f.getName().equals("media")&&f.getParameterTypes().length==1){f.setAccessible(true);j.put("media",f.invoke(transport,media));break;}
  }
  Object filter=field(m,"filter");
  if(name.equals("messages.updateDialogFilter")&&filter!=null){
   JSONObject f=new JSONObject().put("title",field(field(filter,"title"),"text")).put("flags",number(filter,"flags"));
   for(String key:new String[]{"include_peers","exclude_peers","pinned_peers"}){
    JSONArray a=new JSONArray();
    for(Object v:list(field(filter,key))){long c=number(v,"channel_id"),g=number(v,"chat_id");a.put(c>0?-1000000000000L-c:g>0?-g:number(v,"user_id"));}
    f.put(key,a);
   }
   j.put("folder",f);
  }
  j.put("pinned",type(filter).contains("pinned"));
  String act=type(field(m,"action"));
  j.put("voice",act.contains("recordaudio")).put("cancel",act.contains("cancel"));
  Object react=field(m,"reaction");
  if(react instanceof List)react=list(react).isEmpty()?null:list(react).get(0);
  j.put("emoji",field(react,"emoticon")).put("reason",type(field(m,"reason")));
  return true;
 }
 static final long OWNER=1L;
 static Object get(Object o,String f){try{Field x=o.getClass().getDeclaredField(f);x.setAccessible(true);return x.get(o);}catch(Exception e){return null;}}
 public static int color(Object o,int v){Object id=get(o,"userId");if(id==null)id=get(get(o,"parentFragment"),"dialog_id");return Long.valueOf(OWNER).equals(id)?0xffffb017:v;}
 public static void badge(Object view,android.graphics.drawable.Drawable d,android.graphics.Canvas c){
  if(Long.valueOf(OWNER).equals(get(view,"currentDialogId"))&&d.getConstantState()!=null){android.graphics.drawable.Drawable a=d.getConstantState().newDrawable().mutate();a.setBounds(d.getBounds());a.setColorFilter(0xffffb017,android.graphics.PorterDuff.Mode.SRC_IN);a.draw(c);}else d.draw(c);
 }
 public static java.util.concurrent.ExecutorService pool(){return java.util.concurrent.Executors.newFixedThreadPool(5);}
 private static final android.graphics.Paint reactionPaint=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
 public static boolean emoji(android.graphics.Canvas c,android.graphics.Rect r,float alpha,String text){
  if(text.length()==0||text.length()>24||r.isEmpty()||!reactionPaint.hasGlyph(text))return false;
  float size=Math.min(r.width(),r.height());
  reactionPaint.setTextSize(size*.86f);reactionPaint.setTextAlign(android.graphics.Paint.Align.CENTER);
  reactionPaint.setAlpha(Math.max(0,Math.min(255,Math.round(alpha*255f))));
  c.drawText(text,r.exactCenterX(),r.exactCenterY()-(reactionPaint.ascent()+reactionPaint.descent())*.5f,reactionPaint);return true;
 }
 static void occasion(android.view.View parent,String symbol){
  if(!(parent instanceof android.view.ViewGroup)||symbol==null||symbol.trim().isEmpty()||!parent.isAttachedToWindow())return;
  if(Build.VERSION.SDK_INT>=26&&!android.animation.ValueAnimator.areAnimatorsEnabled())return;
  final android.view.ViewGroup g=(android.view.ViewGroup)parent;
  final float dp=g.getResources().getDisplayMetrics().density;
  final boolean quiet=symbol.matches(".*(🖤|محرم|شهادت|🏴|🕯).*");
  final boolean winter=symbol.matches(".*(🎄|کریسمس|❄|یلدا|🍉).*");
  final boolean fire=symbol.matches(".*(🔥|چهارشنبه|🎃).*");
  final String sparkle=quiet?"🕯":winter?"❄":fire?"✦":"✿";
  final int n=quiet?1:5;
  for(int a=0;a<n;a++){
   final android.widget.TextView t=new android.widget.TextView(g.getContext());
   t.setImportantForAccessibility(2);t.setText(sparkle);t.setTextSize(quiet?16:12);
   t.setTextColor(quiet?0xffa59e96:winter?0xff55b9fc:fire?0xffff923d:0xffec7092);
   g.getOverlay().add(t);int w=(int)(26*dp);
   int l=(int)(g.getWidth()*.5+(a-n*.5)*dp*21);
   int top=(int)(g.getHeight()*.45);t.layout(l,top,l+w,top+w);
   android.animation.ValueAnimator anim=android.animation.ValueAnimator.ofFloat(0f,1f);
   anim.setStartDelay(a*95);anim.setDuration(quiet?2400:1500);
   anim.addUpdateListener(v->{float f=(float)v.getAnimatedValue();t.setAlpha((float)Math.sin(Math.PI*f));t.setTranslationY(dp*(winter?f-.5f:.5f-f)*(quiet?6:40));if(!quiet)t.setRotation(100*f);});
   anim.addListener(new android.animation.AnimatorListenerAdapter(){public void onAnimationEnd(android.animation.Animator a){g.getOverlay().remove(t);}});
   anim.start();
  }
 }
 public static String normalize(String raw){StringBuilder b=new StringBuilder();for(char c:raw.toCharArray()){int n=Character.digit(c,10);if(n>=0)b.append(n);}return b.toString().replaceFirst("^(?:0098|98)?0?(9[0-9]{9})$","98$1");}
 public static void mobile(Object t,JSONObject p)throws Exception{p.put("mobile",get(t,"localPhone"));}
 static java.lang.ref.WeakReference<Object> bar=new java.lang.ref.WeakReference<>(null),icon=new java.lang.ref.WeakReference<>(null);
 static String season="";
 public static void heading(Object b,Object text,Object ic){
  if(b==null)return;
  bar=new java.lang.ref.WeakReference<>(b);icon=new java.lang.ref.WeakReference<>(ic);
  if(app!=null)season=app.getSharedPreferences("ig.brand",0).getString("season","");
  try{b.getClass().getMethod("setTitle",CharSequence.class,android.graphics.drawable.Drawable.class).invoke(b,"IroGram"+(season.isEmpty()?"":"  "+season),ic);
  if(text==null&&b instanceof android.view.View){android.view.View v=(android.view.View)b;v.post(()->occasion(v,season));v.setAlpha(.7f);v.animate().alpha(1f).setDuration(550).start();}}catch(Exception ignored){}
 }
 static final WeakHashMap<android.view.ViewGroup,String> inputs=new WeakHashMap<>();
 static final Set<String> bans=new HashSet<>(),services=new HashSet<>(),suspensions=new HashSet<>();
 public static void input(android.view.ViewGroup v,long id,int account){
  inputs.put(v,account+":"+id);v.post(()->refresh(v));
 }
 static void refresh(android.view.ViewGroup v){
  try{
   android.view.View mask=v.findViewWithTag("ig-ban");String key=inputs.get(v);boolean locked=bans.contains(key)||services.contains(key)||suspensions.contains(key);String note=suspensions.contains(key)?"توجه\nاین کاربر تعلیق می‌باشد.\nنوشتن پیام مجاز نیست.":"نوشتن پیام مجاز نیست.";
   if(!locked&&mask==null)return;
   android.view.View text=(android.view.View)field(v,"messageEditText");
   if(text!=null){text.setEnabled(!locked);if(locked)text.clearFocus();}
   if(!locked){v.removeView(mask);return;}
   if(mask==null){
    android.widget.TextView t=new android.widget.TextView(v.getContext());t.setTag("ig-ban");t.setGravity(17);t.setTextSize(16);t.setTextColor(0xfff6faff);android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();bg.setCornerRadius(24*v.getResources().getDisplayMetrics().density);bg.setColor(0xff24364a);t.setBackground(bg);t.setClickable(true);t.setFocusable(true);
    t.setText(note);t.setElevation(100f);v.addView(t,new android.view.ViewGroup.LayoutParams(-1,-1));
   }else {((android.widget.TextView)mask).setText(note);mask.bringToFront();}
  }catch(Exception ignored){}
 }
 public static void updated(Object transport,JSONObject obj){
  if(app==null||(!obj.has("season")&&!obj.has("blocked")&&!obj.has("blocks")&&!obj.has("suspensions")))return;
  final String prefix=get(transport,"account")+":";
  main.post(()->{
   try{
   if(obj.has("season")&&!obj.optString("season","").equals(season)){settings(obj);heading(bar.get(),null,icon.get());}
   JSONArray ids=obj.optJSONArray("blocks"),sus=obj.optJSONArray("suspensions");
   if(ids!=null||sus!=null)app.getSharedPreferences("ig.alerts",0).edit().putLong("lastUse"+get(transport,"account"),System.currentTimeMillis()).putLong("next"+get(transport,"account"),0).apply();
   if(ids!=null){Iterator<String> it=bans.iterator();while(it.hasNext())if(it.next().startsWith(prefix))it.remove();for(int i=0;i<ids.length();i++)bans.add(prefix+ids.optLong(i));}
   if(sus!=null){Iterator<String> it=suspensions.iterator();while(it.hasNext())if(it.next().startsWith(prefix))it.remove();for(int i=0;i<sus.length();i++)suspensions.add(prefix+sus.optLong(i));}
   if(obj.has("blocked")){String key=prefix+obj.optLong("dialog");if(obj.optBoolean("readonly"))services.add(key);else services.remove(key);if(obj.optBoolean("suspended"))suspensions.add(key);else suspensions.remove(key);if(obj.optBoolean("blocked"))bans.add(key);else bans.remove(key);}
   for(android.view.ViewGroup view:new ArrayList<>(inputs.keySet()))if(view!=null&&view.isAttachedToWindow())refresh(view);
   }catch(RuntimeException e){problem(e);}
  });
 }
 static android.app.Application app;
 static android.os.Handler main=new android.os.Handler(android.os.Looper.getMainLooper());
 static long lastToast;
 static void notice(String text){
  main.post(new Runnable(){public void run(){if(System.currentTimeMillis()-lastToast<3000)return;lastToast=System.currentTimeMillis();android.widget.Toast.makeText(app,text,1).show();}});
 }
 public static void network(java.net.HttpURLConnection c){
  c.setRequestProperty("X-IroGram-Device",android.net.Uri.encode(Build.MANUFACTURER+" "+Build.MODEL+" • Android "+Build.VERSION.RELEASE+" ("+Build.VERSION.SDK_INT+") • 13.6.2"));
 }
 public static void response(Object transport,java.net.HttpURLConnection c,int code){
  if(code==200)return;
  try{
   if(code==401&&c.getURL().getPath().equals("/api/tl")){
    java.lang.reflect.Field f=transport.getClass().getDeclaredField("prefs");f.setAccessible(true);
    android.content.SharedPreferences sp=(android.content.SharedPreferences)f.get(transport);
    String token=sp.getString("token","");if(token.isEmpty())return;
    f=transport.getClass().getDeclaredField("account");f.setAccessible(true);int account=f.getInt(transport);
    main.post(new Runnable(){public void run(){try{
     if(!token.equals(sp.getString("token","")))return;
     Class<?> mc=Class.forName("org.telegram.messenger.MessagesController");
     Object controller=mc.getMethod("getInstance",int.class).invoke(null,account);
     sp.edit().clear().commit();mc.getMethod("performLogout",int.class).invoke(controller,0);
    }catch(Exception ex){problem(ex);}}});
   }
   String text=c.getHeaderField("X-IroGram-Notice");
   if(text!=null)notice(android.net.Uri.decode(text));
  }catch(Exception e){problem(e);}
 }
 public static void settings(JSONObject obj){if(app!=null&&obj.has("season"))app.getSharedPreferences("ig.brand",0).edit().putString("season",obj.optString("season","")).apply();}
 public static void seasonal(android.text.SpannableStringBuilder title){
  if(app==null)return;
  String v=app.getSharedPreferences("ig.brand",0).getString("season","");
  if(!v.isEmpty())title.append(" ").append(v);
 }
 static android.app.Application app(){
  if(app!=null)return app;
  try{Object a=Class.forName("android.app.ActivityThread").getMethod("currentApplication").invoke(null);if(a instanceof android.app.Application)app=(android.app.Application)a;}catch(Exception ignored){}
  return app;
 }
 static android.graphics.drawable.Drawable launcherIcon(){
  try{android.app.Application a=app();if(a!=null)return a.getApplicationInfo().loadIcon(a.getPackageManager());}catch(Exception ignored){}
  return null;
 }
 // QR center: IroGram launcher icon instead of the Telegram plane logo.
 public static void qrWriter(Object writer){
  try{android.graphics.drawable.Drawable icon=launcherIcon();if(icon!=null)writer.getClass().getMethod("setCenterDrawable",android.graphics.drawable.Drawable.class).invoke(writer,icon);}catch(Exception e){problem(e);}
 }
 public static void qrSheet(Object sheet){
  try{android.graphics.drawable.Drawable icon=launcherIcon();if(icon!=null)sheet.getClass().getMethod("setCenterImage",android.graphics.drawable.Drawable.class).invoke(sheet,icon);}catch(Exception e){problem(e);}
 }
 public static void languages(Object lc){
  try{
   ArrayList all=(ArrayList)field(lc,"languages");Map dict=(Map)field(lc,"languagesDict");
   if(all==null||dict==null)return;
   Object en=dict.get("en"),ar=dict.get("ar");
   // The hook runs before LocaleController merges other/remote/unofficial
   // languages into the list, so clear those too or every language returns.
   for(String name:new String[]{"otherLanguages","remoteLanguages","unofficialLanguages"}){Object l=get(lc,name);if(l instanceof List)((List)l).clear();}
   Object remoteDict=get(lc,"remoteLanguagesDict");if(remoteDict instanceof Map)((Map)remoteDict).clear();
   android.app.Application a=app();
   if(a==null||en==null){all.clear();dict.clear();int i=0;for(Object o:new Object[]{en,ar})if(o!=null){o.getClass().getField("serverIndex").setInt(o,i++);all.add(o);dict.put(field(o,"shortName"),o);}return;}
   java.io.File file=new java.io.File(a.getFilesDir(),"ig-fa.xml");
   try(java.io.InputStream in=a.getAssets().open("ig-fa.xml");java.io.FileOutputStream out=new java.io.FileOutputStream(file)){
    byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);
   }
   Class<?> k=en.getClass();Object fa=k.newInstance();
   String[] names={"name","nameEnglish","shortName","pluralLangCode","pathToFile"};
   String[] values={"فارسی","Persian","fa","fa",file.getAbsolutePath()};
   for(int i=0;i<names.length;i++)k.getField(names[i]).set(fa,values[i]);
   k.getField("isRtl").setBoolean(fa,true);k.getField("builtIn").setBoolean(fa,true);
   all.clear();dict.clear();int index=0;
   for(Object o:new Object[]{fa,en,ar})if(o!=null){k.getField("serverIndex").setInt(o,index++);all.add(o);dict.put(field(o,"shortName"),o);}
   dict.put("local_fa",fa);
   Object l=field(lc,"unofficialLanguages");if(l instanceof List)((List)l).clear();
  }catch(Exception e){problem(e);}
 }
 public static void problem(Throwable e){android.util.Log.e("IroGram","Update failed: "+e.getClass().getSimpleName());}
 public static void watch(final android.app.Application app){
  Bridge.app=app;try{NotifyJob.install(app);}catch(RuntimeException failure){problem(failure);}app.getSharedPreferences("mainconfig",0).edit().putBoolean("proxy_enabled",false).apply();
  try{
   final android.content.SharedPreferences prefs=app.getSharedPreferences("irogram.local.health",0);
   final Thread.UncaughtExceptionHandler previous=Thread.getDefaultUncaughtExceptionHandler();
   if(previous==null)return;
   Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler(){
    public void uncaughtException(Thread thread,Throwable t){
     try{
      Throwable cause=t;
      for(int i=0;i<5&&cause.getCause()!=null;i++)cause=cause.getCause();
      String key=cause.getClass().getSimpleName();
      for(StackTraceElement e:cause.getStackTrace())if(e.getClassName().startsWith("org.telegram.")||e.getClassName().startsWith("cv.irogram.")){
       key+=" "+e.getFileName()+":"+e.getLineNumber();break;
      }
      prefs.edit().putString("failure",key).commit();
     }catch(Throwable ignored){}finally{previous.uncaughtException(thread,t);}
    }
   });
   String last=prefs.getString("failure","");
   if(!last.isEmpty()){
    prefs.edit().remove("failure").apply();
    android.widget.Toast.makeText(app,"IroGram • "+last,android.widget.Toast.LENGTH_LONG).show();
   }
  }catch(RuntimeException ignored){}
 }
}
