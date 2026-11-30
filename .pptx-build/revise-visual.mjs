import fs from 'node:fs/promises';
import path from 'node:path';
import {PresentationFile,FileBlob} from '@oai/artifact-tool';
import {applyPresentationChartFont} from '/Users/Admin/.codex/plugins/cache/openai-primary-runtime/presentations/26.1025.11240/skills/presentations/container_tools/artifact_tool_utils.mjs';
const ROOT='/Users/Admin/Desktop/课程作业/javaEE/课程设计';
const BUILD=path.join(ROOT,'.pptx-build/v2');
const P=await PresentationFile.importPptx(await FileBlob.load(path.join(ROOT,'交付文件/AI模拟面试与能力提升平台_课程设计规划方案_15页.pptx')));
const FONT='Hiragino Sans GB';
const C={navy:'#15344B',teal:'#087F8C',blue:'#2769A8',ink:'#183448',muted:'#526879',light:'#EFF5F8',paper:'#FFFFFF',pale:'#DCECEF',white:'#FFFFFF',soft:'#B9D1DF',line:'#9CB6C5',cyan:'#72D3D4'};
const titles=['','项目背景与建设目标','角色与功能范围','核心业务流程','技术选型与总体架构','数据库与接口设计','多轮面试与动态追问','AI 调用与轻量 RAG 设计','多维评分与成长推荐','简历分析与个性化面试','页面规划与语音交互','安全、降级与部署方案','测试计划与验收目标','项目分工与六周开发计划','预期效果与后续扩展'];
const snapshots=await P.inspect({select:'$.slides[*]',include:['id','index','elements.id','elements.kind']});
for(const row of snapshots.records)P.delete(row.elements.map(e=>e.id));
function txt(s,t,x,y,w,h,size=22,color=C.ink,bold=false,align='left'){
 const o=s.shapes.add({geometry:'textbox',name:t.replace(/\n/g,' ').slice(0,70),position:{left:x,top:y,width:w,height:h},fill:'none',line:{fill:'none',width:0}});
 o.text=t;o.text.style={typeface:FONT,fontSize:size,color,bold,alignment:align,verticalAlignment:'top',insets:0,autoFit:'none',wrap:'square'};return o;
}
function node(s,title,body,x,y,w,h,{fill=C.light,border=C.line,color=C.navy,size=23,bodySize=19,geometry='roundRect',dark=false}={}){
 const o=s.shapes.add({geometry,name:title,position:{left:x,top:y,width:w,height:h},fill,line:{style:'solid',fill:border,width:1.4},borderRadius:geometry==='roundRect'?10:undefined});
 o.text.style={typeface:FONT,fontSize:size,color,alignment:'center',verticalAlignment:'middle',insets:{left:10,right:10,top:8,bottom:8},autoFit:'none'};
 o.text=body?[[{run:title,style:{bold:true,fontSize:`${size}px`,color,typeface:FONT}}],[{run:body,style:{fontSize:`${bodySize}px`,color:dark?C.soft:C.muted,typeface:FONT}}]]:[[{run:title,style:{bold:true,fontSize:`${size}px`,color,typeface:FONT}}]];
 return o;
}
function link(s,a,b,{from='right',to='left',color=C.line,dashed=false,arrow=true,both=false,kind='straight',width=2}={}){
 const c=s.shapes.connect(a,b,{kind,fromSide:from,toSide:to,line:{style:dashed?'dashed':'solid',fill:color,width},tail:arrow?{type:'triangle',width:'sm',length:'sm'}:undefined,head:both?{type:'triangle',width:'sm',length:'sm'}:undefined});return c;
}
function line(s,x1,y1,x2,y2,color=C.line,width=1.5,dash=false){return s.shapes.add({geometry:'line',position:{left:x1,top:y1,width:x2-x1,height:y2-y1},fill:'none',line:{fill:color,width,style:dash?'dashed':'solid'}});}
function frame(s,x,y,w,h,label){const o=s.shapes.add({geometry:'rect',name:label,position:{left:x,top:y,width:w,height:h},fill:'none',line:{fill:C.line,width:1.5,style:'dashed'}});txt(s,label,x+18,y-32,w-36,30,20,C.teal,true);return o;}
function base(i,{dark=false}={}){const s=P.slides.items[i-1];s.background.fill=dark?C.navy:C.paper;if(titles[i-1])txt(s,titles[i-1],64,45,1152,55,38,dark?C.white:C.navy,true);txt(s,String(i).padStart(2,'0'),1170,674,46,20,15,dark?C.soft:C.muted,false,'right');return s;}
function table(s,values,x,y,w,h,widths,size=21){
 const t=s.tables.add({rows:values.length,columns:values[0].length,left:x,top:y,width:w,height:h,columnWidths:widths,values});t.styleOptions={headerRow:true,bandedRows:false};t.borders.assign({fill:C.paper,width:0});
 for(let r=0;r<values.length;r++){t.rows[r].height=h/values.length;for(let c=0;c<values[0].length;c++){let cell=t.getCell(r,c);cell.fill=r===0?C.navy:r%2?C.light:C.paper;cell.text.style={typeface:FONT,fontSize:size,color:r===0?C.white:C.ink,bold:r===0||c===0,verticalAlignment:'middle',insets:12,autoFit:'none'};}}return t;
}
function bar(s,categories,values,x,y,w,h,{percent=false,color=C.teal,max}={}){
 categories=[...categories].reverse();values=[...values].reverse();
 const ch=s.charts.add('bar',{position:{left:x,top:y,width:w,height:h},categories,series:[{name:percent?'默认权重':'接口数量',values,valuesFormatCode:percent?'0%':'0',fill:color}],barOptions:{direction:'bar',grouping:'clustered',gapWidth:75},hasLegend:false,xAxis:{visible:true,textStyle:{fontSize:19,fill:C.ink},line:{fill:'none',width:0}},yAxis:{visible:false,min:0,max:max??(percent?.3:20),majorGridlines:null},dataLabels:{showValue:true,numberFormatCode:percent?'0%':'0',position:'outEnd',textStyle:{fontSize:20,bold:true,fill:C.navy}},chartFill:'none',chartLine:{fill:'none',width:0},plotAreaFill:'none'});applyPresentationChartFont(ch,{fontFamily:FONT});return ch;
}
//1 cover
{
const s=base(1,{dark:true});txt(s,'JavaEE 课程设计',80,80,1000,40,22,C.soft);txt(s,'AI 模拟面试\n与能力提升平台',80,211,1100,170,56,C.white,true);txt(s,'规划方案汇报',84,432,980,46,27,C.cyan,true);txt(s,'李明泽　刘宏硕　林振荣',84,594,1000,36,23,C.white);txt(s,'需求分析　系统设计　实施计划',84,643,1000,28,18,C.soft);
}
//2 needs mapped to planned response
{
const s=base(2);txt(s,'面向计算机专业学生的日常求职训练',64,125,1100,38,24,C.teal,true);
txt(s,'需求痛点',85,194,420,35,23,C.navy,true);txt(s,'设计回应',663,194,500,35,23,C.navy,true);
const rows=[['练习机会有限','按岗位发起文字或语音面试'],['反馈缺少依据','用评分理由与回答证据支持复盘'],['通用题库缺少针对性','分别设置 Java 后端与 Web 前端能力模型'],['练习与个人经历脱节','以简历技能和项目经历驱动追问']];
rows.forEach((r,i)=>{let y=253+i*82;const a=txt(s,r[0],85,y+12,392,40,23,C.ink);const b=node(s,r[1],'',663,y,510,59,{fill:i%2?C.pale:C.light,size:22,border:'none'});link(s,a,b,{color:C.teal});});
txt(s,'目标：让学生知道本次问题在哪里，以及下一次应练什么',85,621,1100,42,24,C.teal,true);
}
//3 two use case trees
{
const s=base(3);txt(s,'按角色组织用例，并校验个人数据归属',64,125,1100,34,23,C.muted);
const stu=node(s,'学生','',77,286,148,86,{geometry:'ellipse',fill:C.navy,color:C.white,border:C.navy,size:25});
const adm=node(s,'管理员','',679,286,148,86,{geometry:'ellipse',fill:C.teal,color:C.white,border:C.teal,size:25});
const u1=node(s,'练习','岗位、面试、简历',300,192,278,74);const u2=node(s,'复盘','评分报告、历史记录',300,292,278,74);const u3=node(s,'提升','成长曲线、学习推荐',300,392,278,74);
const a1=node(s,'内容维护','岗位、题库、知识库',900,192,302,74);const a2=node(s,'评价配置','能力模型、评分权重',900,292,302,74);const a3=node(s,'运营维护','学习资源、用户状态',900,392,302,74);
[u1,u2,u3].forEach(b=>link(s,stu,b,{kind:'elbow',color:C.line}));[a1,a2,a3].forEach(b=>link(s,adm,b,{kind:'elbow',color:C.line}));
txt(s,'初期岗位',64,538,180,33,23,C.navy,true);txt(s,'Java 后端开发工程师　　Web 前端工程师',255,537,960,38,23,C.teal,true);
txt(s,'范围边界',64,596,180,33,23,C.navy,true);txt(s,'简历支持 PDF、DOCX、MD、TXT；暂不纳入 OCR、在线编辑和招聘投递',255,596,960,61,21,C.muted);
}
//4 semantic loop
{
const s=base(4,{dark:true});txt(s,'岗位面试主流程与可选简历输入',64,123,1100,35,23,C.soft);
const opt={fill:'#20465E',border:'#578298',color:C.white,size:24,bodySize:19,dark:true};
const a=node(s,'01 选择岗位','岗位、难度、输入方式',100,202,284,91,opt);const b=node(s,'02 组卷准备','题型比例与技能覆盖',498,202,284,91,opt);const c=node(s,'03 多轮面试','回答、理解与动态追问',896,202,284,91,opt);
const d=node(s,'04 评估报告','评分、证据与改进建议',896,461,284,91,opt);const e=node(s,'05 短板练习','资料、题目与下一次训练',498,461,284,91,opt);const f=node(s,'06 成长记录','保留历史并更新掌握度',100,461,284,91,opt);
link(s,a,b,{color:C.cyan});link(s,b,c,{color:C.cyan});link(s,c,d,{from:'bottom',to:'top',color:C.cyan});link(s,d,e,{from:'left',to:'right',color:C.cyan});link(s,e,f,{from:'left',to:'right',color:C.cyan});link(s,f,a,{from:'top',to:'bottom',color:C.cyan});
const r=node(s,'可选简历输入','技能摘要与项目经历',498,335,284,76,{...opt,fill:'#15344B',border:'#72D3D4',size:21,bodySize:18});link(s,r,b,{from:'top',to:'bottom',dashed:true,color:C.cyan});
txt(s,'无简历时采用通用岗位面试，简历作为个性化输入',100,614,1080,40,22,C.soft,false,'center');
}
//5 architecture
{
const s=base(5);const b=node(s,'浏览器端','Vue 3 / TypeScript / Element Plus / Pinia / ECharts　　录音与转写 API',250,142,870,78,{size:24,bodySize:20});
const n=node(s,'Nginx 接入层','静态资源、REST 转发与 WebSocket 升级',430,261,510,67,{size:23,bodySize:19});
const app=node(s,'Spring Boot 单体后端','Controller 请求与校验　　Service 业务编排　　Mapper 数据访问',250,370,870,90,{fill:C.navy,border:C.navy,color:C.white,size:25,bodySize:20,dark:true});
const db=node(s,'MySQL 8.0','业务数据与知识片段',102,533,230,77,{size:22});const rd=node(s,'Redis 7','登录状态、缓存、限流',382,533,230,77,{size:22});const ai=node(s,'AI Provider','真实模型与 Mock',662,533,230,77,{size:22});const fl=node(s,'文件存储','音频与简历',942,533,230,77,{size:22});
link(s,b,n,{from:'bottom',to:'top'});link(s,n,app,{from:'bottom',to:'top'});[db,rd,ai,fl].forEach(t=>link(s,app,t,{from:'bottom',to:'top',kind:'elbow'}));
txt(s,'交互',64,165,140,40,21,C.teal,true);txt(s,'接入',64,278,140,40,21,C.teal,true);txt(s,'业务',64,393,140,40,21,C.teal,true);
txt(s,'Java 17、Spring MVC、Spring Security 与 MyBatis-Plus 构成后端技术基础',250,640,950,28,20,C.muted);
}
//6 ER + chart
{
const s=base(6);txt(s,'核心数据关系',64,129,730,37,25,C.navy,true);txt(s,'51 个 REST 接口',850,129,366,37,25,C.teal,true);
const user=node(s,'用户','sys_user',64,281,170,76,{size:22,bodySize:17});const sess=node(s,'面试会话','interview_session',335,281,195,76,{fill:C.navy,color:C.white,border:C.navy,size:22,bodySize:17,dark:true});
const msg=node(s,'面试消息','interview_message',624,184,184,66,{size:21,bodySize:16});const rep=node(s,'评估报告','evaluation_report',624,286,184,66,{size:21,bodySize:16});const abil=node(s,'能力记录','ability_record',624,404,184,66,{size:21,bodySize:16});const res=node(s,'简历','resume',335,470,195,68,{size:22,bodySize:17});
link(s,user,sess,{arrow:false});txt(s,'1 : N',263,291,65,30,17,C.teal,true);
link(s,sess,msg,{from:'right',to:'left',kind:'elbow',arrow:false});link(s,sess,rep,{arrow:false});link(s,sess,abil,{kind:'elbow',arrow:false});
txt(s,'1:N',586,190,36,25,16,C.teal,true);txt(s,'0..1',586,292,36,25,16,C.teal,true);txt(s,'1:N',586,412,36,25,16,C.teal,true);
link(s,res,sess,{from:'top',to:'bottom',dashed:true});txt(s,'可选关联',347,410,170,28,18,C.teal);
bar(s,['管理','面试','简历','认证','AI配置','成长','岗位'],[18,10,8,5,4,3,3],835,187,381,350,{max:20});
txt(s,'另设 1 个 WebSocket 端点',850,555,366,36,21,C.navy,true);
txt(s,'共 12 张业务表，图中展示主线实体；另含岗位、题目、知识、资源、分析结果及 AI 配置',64,603,1140,62,20,C.muted);
}
//7 state & decision rules
{
const s=base(7);txt(s,'主问题在开始时锁定，难度调整作用于追问',64,126,1152,36,23,C.teal,true);
const a=node(s,'创建','CREATED',64,201,175,75,{size:22,bodySize:16});const b=node(s,'运行','RUNNING',290,201,175,75,{size:22,bodySize:16});const c=node(s,'等待回答','WAITING_USER',516,201,210,75,{fill:C.pale,size:22,bodySize:16});const d=node(s,'AI 处理','PROCESSING_AI',516,356,210,75,{size:22,bodySize:16});const e=node(s,'结束','FINISHED',972,201,215,75,{fill:C.teal,color:C.white,border:C.teal,size:22,bodySize:16,dark:true});
link(s,a,b);link(s,b,c);link(s,c,e);txt(s,'达到轮次／时长上限',759,209,198,59,18,C.muted,false,'center');
link(s,c,d,{from:'bottom',to:'top',both:true});txt(s,'提交回答\n生成追问或下一题',756,346,266,67,20,C.muted);
txt(s,'异常终态：ABORTED / TIMEOUT',64,372,404,51,20,C.muted);
line(s,64,478,1216,478,C.pale,1);
txt(s,'追问策略',64,514,180,38,24,C.navy,true);txt(s,'缺点补问，模糊举例\n错误回答验证边界条件',270,514,450,74,22,C.ink);txt(s,'高分增加深度，低分降低难度\n每道主问题最多追问 3 次',756,514,460,74,22,C.ink);
txt(s,'每场 5–8 道主问题，回答异步受理，采用 WebSocket 通知与 REST 对账',64,628,1152,34,21,C.teal,true);
}
//8 RAG chain
{
const s=base(8);txt(s,'使用 MySQL 全文检索与标签过滤，为生成和评分提供岗位知识',64,126,1152,40,22,C.muted);
const x=[64,298,532,766,1000];const ns=[node(s,'题目与回答','岗位、题干、学生回答',x[0],242,186,95,{size:22,bodySize:18}),node(s,'检索知识','关键词与标签\nFULLTEXT',x[1],242,186,95,{size:22,bodySize:18}),node(s,'构建上下文','召回 3–5 条片段\n结合参考答案与简历摘要',x[2],242,186,95,{size:22,bodySize:17}),node(s,'AiProvider','统一调用\n隔离模型细节',x[3],242,186,95,{size:22,bodySize:18,fill:C.navy,color:C.white,border:C.navy,dark:true}),node(s,'输出校验','结构化 JSON\n字段与评分约束',x[4],242,186,95,{size:22,bodySize:18})];
ns.slice(0,4).forEach((n,i)=>link(s,n,ns[i+1],{color:C.teal}));
const m=node(s,'平台默认','如 Qwen-Plus',526,474,202,76,{size:21,bodySize:18});const u=node(s,'用户配置','端点、密钥与模型',760,474,202,76,{size:21,bodySize:18});const mock=node(s,'Mock 兜底','规则与模板',994,474,202,76,{size:21,bodySize:18,fill:C.pale});
link(s,ns[3],m,{from:'bottom',to:'top',kind:'elbow'});link(s,ns[3],u,{from:'bottom',to:'top'});link(s,ns[3],mock,{from:'bottom',to:'top',kind:'elbow',dashed:true,color:C.teal});
txt(s,'路由与容错',64,475,380,37,24,C.navy,true);txt(s,'可配置模型服务\n解析容错、重试后降级',64,528,390,64,22,C.muted);
txt(s,'规则引擎负责轮次、状态和追问上限，模型输出用于生成与评估',64,629,1130,34,21,C.teal,true);
}
//9 score + growth
{
const s=base(9);txt(s,'默认总分构成',64,131,540,37,25,C.navy,true);
const ch=s.charts.add('doughnut',{position:{left:64,top:197,width:530,height:330},categories:['内容','表达','应变','岗位匹配'],series:[{name:'默认评分权重',values:[.5,.3,.1,.1],valuesFormatCode:'0%',points:[{idx:0,fill:C.navy},{idx:1,fill:C.teal},{idx:2,fill:'#3F6F8F'},{idx:3,fill:'#557E8E'}]}],hasLegend:true,legend:{position:'bottom',textStyle:{fontSize:20,fill:C.ink}},doughnutOptions:{holeSize:62,firstSliceAngle:270},dataLabels:{showPercent:true,textStyle:{fontSize:22,bold:true,fill:C.white}},chartFill:'none',chartLine:{fill:'none',width:0}});applyPresentationChartFont(ch,{fontFamily:FONT});
txt(s,'成长与推荐',682,131,534,37,25,C.navy,true);
const s1=node(s,'本次评分','按技能归集表现',710,204,464,67,{size:22,bodySize:18});const s2=node(s,'更新掌握度','旧值 × 0.7 + 本次得分 × 0.3',710,322,464,80,{size:23,bodySize:22,fill:C.pale});const s3=node(s,'学习推荐','(100 − 掌握度) × 岗位技能权重',710,452,464,80,{size:23,bodySize:21});link(s,s1,s2,{from:'bottom',to:'top',color:C.teal});link(s,s2,s3,{from:'bottom',to:'top',color:C.teal});
txt(s,'文字报告 5 维，语音报告 6 维',64,571,570,36,22,C.teal,true);txt(s,'技术正确性、深度、逻辑、岗位匹配、沟通\n语音模式增加语音表现，逐题附证据与理由',64,615,570,52,18,C.muted);
txt(s,'首次取本次得分，同场面试只计入一次\n推荐短板技能对应的资料、题目和练习',710,585,464,69,20,C.muted);
}
//10 resume weights and routes
{
const s=base(10);txt(s,'简历六维默认权重',64,130,550,38,25,C.navy,true);
bar(s,['基础信息','教育背景','技能匹配','项目经历','实践经历','表达规范'],[.1,.1,.25,.25,.1,.2],64,193,535,328,{percent:true,max:.3});
txt(s,'抽取文本并脱敏，输出 3–8 条带证据建议\n按高、中、低风险分级呈现',64,573,545,74,21,C.muted);
const digest=node(s,'脱敏简历摘要','技能、项目与个人经历',708,157,468,79,{fill:C.navy,color:C.white,border:C.navy,size:24,bodySize:19,dark:true});
const stages=[['组卷偏好','优先命中简历技能'],['题干改写','绑定候选人项目语境'],['项目追问','围绕具体经历深挖'],['报告对照','比较自述与回答表现']];
stages.forEach((r,i)=>{const n=node(s,r[0],r[1],846,292+i*77,330,60,{size:21,bodySize:18});link(s,digest,n,{from:'left',to:'left',kind:'elbow',color:C.line});});
txt(s,'保留原题 ID、考查点与评分基准',708,625,490,34,22,C.teal,true);
}
//11 page map + voice chain
{
const s=base(11);table(s,[['页面区域','拟展示内容'],['练习入口','岗位要求、参数设置、可选简历与重点技能'],['面试房间','问题、输入区、倒计时、轮次与追问次数'],['复盘与管理','报告、历史、成长与推荐，题库及权重维护']],64,139,1152,239,[230,922],22);
txt(s,'浏览器语音交互',64,421,1152,38,25,C.navy,true);
const labs=[['录制音频','MediaRecorder'],['语音转写','Web Speech API'],['校对转写','支持手工修改'],['提交与分析','音频与文本一并保存']];const nodes=labs.map((r,i)=>node(s,r[0],r[1],64+i*300,492,252,80,{size:22,bodySize:18}));nodes.slice(0,3).forEach((n,i)=>link(s,n,nodes[i+1],{color:C.teal}));
txt(s,'使用时长、字数、语速与停顿等信号；识别不可用时可切换手工转写或文字',64,625,1152,36,21,C.muted);
}
//12 deployment topology with guardrails
{
const s=base(12);const browser=node(s,'浏览器','学生端 / 管理端',64,263,168,73,{size:22,bodySize:18});frame(s,292,148,686,342,'Docker Compose');
const nginx=node(s,'Nginx','静态页面与反向代理',332,215,218,71,{size:23,bodySize:18});const fe=node(s,'前端构建容器','输出静态资源',332,368,218,70,{size:22,bodySize:18});const back=node(s,'Spring Boot','业务、鉴权与 AI 编排',660,215,260,71,{fill:C.navy,color:C.white,border:C.navy,dark:true,size:23,bodySize:18});
const mysql=node(s,'MySQL','业务数据',598,365,110,72,{size:19,bodySize:16});const redis=node(s,'Redis','状态与限流',720,365,110,72,{size:19,bodySize:16});const files=node(s,'上传卷','简历与音频',842,365,110,72,{size:19,bodySize:16});const model=node(s,'外部 AI','兼容模型接口',1032,215,184,71,{size:23,bodySize:18});
link(s,browser,nginx,{kind:'elbow'});link(s,fe,nginx,{from:'top',to:'bottom',dashed:true});link(s,nginx,back);[mysql,redis,files].forEach(a=>link(s,back,a,{from:'bottom',to:'top',kind:'elbow'}));link(s,back,model);
const cols=[['访问控制','JWT、角色授权与数据归属校验'],['敏感信息','简历字段脱敏，API Key 加密存储'],['异常恢复','模型重试与 Mock 降级，报告可重试']];
cols.forEach((r,i)=>{txt(s,r[0],64+i*400,542,370,36,24,C.teal,true);txt(s,r[1],64+i*400,590,370,69,21,C.muted);});
}
//13 keep concise evidence-appropriate table
{
const s=base(13);table(s,[['验收方向','计划检查项与目标'],['业务流程','2 个岗位，每岗至少 20 题、覆盖 4 类题型\n贯通面试、报告、历史、成长与推荐'],['AI 与评分','每岗准备 20 条人工标注问答\n至少 80% 样本与人工基准分差不超过 15 分'],['简历与个性化','验证 4 种格式、脱敏、六维评分与证据建议\n校验题干改写保留原题评分基准'],['工程质量','后端行覆盖率目标 ≥60%，前端行 ≥70%／分支 ≥60%\n检查权限、异常恢复、Compose 启动和离线链路']],64,146,1152,405,[224,928],22);
const phases=['单元测试','接口集成测试','端到端测试','AI 质量抽测'];const ns=phases.map((t,i)=>node(s,t,'',64+i*300,603,252,44,{size:20,fill:C.light,border:'none'}));ns.slice(0,3).forEach((n,i)=>link(s,n,ns[i+1],{color:C.teal}));
}
//14 timeline
{
const s=base(14);const people=[['李明泽','总体方案、需求与数据库设计'],['刘宏硕','面试流程、AI 追问与评分规则'],['林振荣','页面原型、语音方案与测试计划']];
people.forEach((r,i)=>{txt(s,r[0],64+i*400,146,360,35,26,C.navy,true);txt(s,r[1],64+i*400,195,360,62,21,C.muted);});
txt(s,'方案阶段职责',64,268,1152,28,18,C.muted);
line(s,150,370,1150,370,C.line,3);
const ms=[['W1','基础工程','认证、岗位与题库'],['W2','文字面试','状态机与动态追问'],['W3','报告历史','评分与证据记录'],['W4','语音知识库','转写与轻量 RAG'],['W5','提升管理','推荐与后台维护'],['W6','测试部署','验收与演示准备']];
ms.forEach((r,i)=>{const cx=150+i*200;node(s,'','',cx-9,361,18,18,{geometry:'ellipse',fill:i%2?C.teal:C.navy,border:C.paper,size:1});txt(s,r[0],cx-66,317,132,35,24,C.teal,true,'center');txt(s,r[1],cx-90,411,180,38,23,C.navy,true,'center');txt(s,r[2],cx-90,460,180,64,19,C.muted,false,'center');});
txt(s,'增量规划',64,587,200,40,24,C.navy,true);txt(s,'主流程稳定后安排简历分析、个性化面试和用户 AI 配置',267,585,949,70,23,C.teal,true);
}
//15 expected value
{
const s=base(15,{dark:true});txt(s,'预期为学生建立可重复的练习与复盘过程',64,128,1152,38,24,C.soft);
const style={fill:'#20465E',border:'#578298',color:C.white,size:28,bodySize:19,dark:true,geometry:'ellipse'};
const a=node(s,'岗位练习','针对目标岗位准备',108,243,250,150,style);const b=node(s,'证据反馈','理解评分与建议',514,243,250,150,style);const c=node(s,'能力提升','按短板安排训练',920,243,250,150,style);link(s,a,b,{color:C.cyan});link(s,b,c,{color:C.cyan});
txt(s,'课程设计重点',108,491,300,36,25,C.cyan,true);txt(s,'后端分层、权限控制、数据建模、实时通信与 AI 服务集成',514,490,656,73,23,C.white);
txt(s,'后续扩展',108,591,300,36,25,C.cyan,true);txt(s,'增加岗位与题库，优化检索，持续校准评分和推荐规则',514,589,656,73,23,C.soft);
}
await fs.mkdir(path.join(BUILD,'renders'),{recursive:true});
await (await PresentationFile.exportPptx(P)).save(path.join(BUILD,'candidate.pptx'));
for(let i=0;i<15;i++){const s=P.slides.items[i];await fs.writeFile(path.join(BUILD,'renders',`slide-${String(i+1).padStart(2,'0')}.png`),new Uint8Array(await (await P.export({slide:s,format:'png',scale:1})).arrayBuffer()));const l=await s.export({format:'layout'});await fs.writeFile(path.join(BUILD,'renders',`slide-${String(i+1).padStart(2,'0')}.json`),await l.text());}
console.log('Revised 15 slides, charts on 6, 9, 10');
