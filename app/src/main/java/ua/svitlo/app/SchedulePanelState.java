package ua.svitlo.app;
final class SchedulePanelState {
 private String key="";
 private boolean tomorrow,changesOpen;
 void resetFor(String next){if(!key.equals(next)){key=next;tomorrow=false;changesOpen=false;}}
 boolean selectDay(boolean next){if(tomorrow==next)return false;tomorrow=next;changesOpen=false;return true;}
 boolean isTomorrow(){return tomorrow;}
 boolean isChangesOpen(){return changesOpen;}
 void toggleChanges(){changesOpen=!changesOpen;}
}
