package com.gtavtools.timecycle

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.graphics.Color
import android.widget.*
import android.text.TextWatcher
import android.text.Editable
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets

class MainActivity : Activity() {
    private var editor: XmlEditor? = null
    private var filename = "timecycle.xml"
    private lateinit var status: TextView
    private lateinit var search: EditText
    private lateinit var groups: Spinner
    private lateinit var list: ListView
    private var rows = listOf<XmlEditor.Parameter>()
    private var groupNames = listOf("All groups")
    private var pending: ByteArray? = null
    private var busy = false
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply { orientation=1; setPadding(16,16,16,16); setBackgroundColor(Color.rgb(16,22,30)) }
        root.setOnApplyWindowInsetsListener { v,i -> val b=i.systemWindowInsetBottom; v.setPadding(16,16+i.systemWindowInsetTop,16,16+b); i }
        fun label(s:String,size:Float)=TextView(this).apply { text=s; textSize=size; setTextColor(Color.WHITE) }
        root.addView(label("TIMECYCLE / EDITOR",24f)); status=label("Open a GTA V XML file",14f); root.addView(status)
        fun bar(vararg actions: Pair<String,()->Unit>) { val line=LinearLayout(this); actions.forEach { (s,a)-> line.addView(Button(this).apply { text=s; setOnClickListener { if(!busy) a() } },LinearLayout.LayoutParams(0,-2,1f)) }; root.addView(line) }
        bar("Open" to { open() },"Export" to { save(false) },"Backup" to { save(true) })
        bar("Undo" to { editor?.undo(); refresh() },"Redo" to { editor?.redo(); refresh() },"Restore" to { editor?.let { old -> AlertDialog.Builder(this).setMessage("Restore imported original?").setPositiveButton("Restore") { _,_-> load(old.original) }.setNegativeButton("Cancel",null).show() } })
        search=EditText(this).apply { hint="Search parameters"; isSingleLine=true }; root.addView(search)
        groups=Spinner(this); root.addView(groups)
        list=ListView(this); root.addView(list,LinearLayout.LayoutParams(-1,0,1f)); setContentView(root)
        search.addTextChangedListener(object:TextWatcher { override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}; override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){refresh()}; override fun afterTextChanged(s:Editable?){} })
        groups.onItemSelectedListener=object:android.widget.AdapterView.OnItemSelectedListener { override fun onNothingSelected(p:android.widget.AdapterView<*>?){}; override fun onItemSelected(p:android.widget.AdapterView<*>?,v:View?,pos:Int,id:Long){refresh()} }
        list.setOnItemClickListener { _,_,pos,_-> edit(rows[pos]) }
        refresh()
    }
    private fun open() { val action={ startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply { type="*/*"; addCategory(Intent.CATEGORY_OPENABLE) },1) }; if(editor!=null) AlertDialog.Builder(this).setMessage("Opening another file replaces this session. Export changes first.").setPositiveButton("Open") { _,_->action() }.setNegativeButton("Cancel",null).show() else action() }
    private fun load(bytes:ByteArray) { busy=true; status.text="Parsing XML…"; Thread { val result=runCatching { XmlEditor(bytes) }; runOnUiThread { busy=false; result.onSuccess { editor=it; groupNames=listOf("All groups")+it.parameters.map { p->p.group }.distinct(); groups.adapter=ArrayAdapter(this,android.R.layout.simple_spinner_dropdown_item,groupNames); refresh() }.onFailure { error(it) ; refresh() } } }.start() }
    private fun refresh() { val e=editor ?: return; val group=groupNames.getOrElse(groups.selectedItemPosition){"All groups"}; val q=search.text.toString(); rows=e.parameters.filter { (group=="All groups"||it.group==group)&& (it.name.contains(q,true)||it.group.contains(q,true)) }; status.text="$filename • ${rows.size}/${e.parameters.size} parameters"; list.adapter=object:ArrayAdapter<XmlEditor.Parameter>(this,android.R.layout.simple_list_item_2,android.R.id.text1,rows) { override fun getView(position:Int,convertView:View?,parent:ViewGroup):View { val v=super.getView(position,convertView,parent); val p=getItem(position)!!; v.findViewById<TextView>(android.R.id.text1).text=p.name + if(p.value!=p.initial) " *" else ""; v.findViewById<TextView>(android.R.id.text2).text=p.value; return v } } }
    private fun edit(p:XmlEditor.Parameter) { if(busy)return; val box=EditText(this).apply { setText(p.value); setSingleLine(false); minLines=3 }; val d=AlertDialog.Builder(this).setTitle(p.name).setMessage("${p.group}\nOriginal: ${p.initial}\nEdit values in original order.").setView(box).setPositiveButton("Apply",null).setNeutralButton("Reset",null).setNegativeButton("Cancel",null).create(); d.setOnShowListener { d.getButton(-1).setOnClickListener { try { editor?.edit(p,box.text.toString()); refresh(); d.dismiss() } catch(e:Exception){box.error=e.message} }; d.getButton(-3).setOnClickListener { box.setText(p.initial) } }; d.show() }
    private fun save(backup:Boolean) { val e=editor?:return; try { pending=if(backup)e.original else e.export(); startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply { type="text/xml"; addCategory(Intent.CATEGORY_OPENABLE); putExtra(Intent.EXTRA_TITLE,if(backup)"original_$filename" else "edited_$filename") },2) } catch(t:Exception){error(t)} }
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) { super.onActivityResult(requestCode,resultCode,data); if(resultCode!=RESULT_OK){pending=null;return}; val uri=data?.data?:return; try { if(requestCode==1){ val name=contentResolver.query(uri,null,null,null,null)?.use { c-> if(c.moveToFirst()) c.getString(c.getColumnIndexOrThrow(android.provider.OpenableColumns.DISPLAY_NAME)) else null } ?: "timecycle.xml"; val bytes=contentResolver.openInputStream(uri)!!.use { input-> val out=java.io.ByteArrayOutputStream(); val b=ByteArray(8192); while(true){val n=input.read(b);if(n<0)break; require(out.size()+n<=32*1024*1024){"File exceeds 32 MB"};out.write(b,0,n)};out.toByteArray() }; filename=name; load(bytes) } else if(requestCode==2){ val bytes=pending?:return; contentResolver.openOutputStream(uri,"wt")!!.use { it.write(bytes) }; pending=null; Toast.makeText(this,"Saved",Toast.LENGTH_SHORT).show() } } catch(t:Exception){error(t)} }
    private fun error(t:Throwable){ AlertDialog.Builder(this).setTitle("Error").setMessage(t.message?:"Operation failed").setPositiveButton("OK",null).show() }
}
