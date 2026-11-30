import fs from 'node:fs/promises';
import path from 'node:path';
import {Presentation,PresentationFile} from '@oai/artifact-tool';
import {applyPresentationChartFont} from '/Users/Admin/.codex/plugins/cache/openai-primary-runtime/presentations/26.1025.11240/skills/presentations/container_tools/artifact_tool_utils.mjs';
const ROOT='/Users/Admin/Desktop/课程作业/javaEE/课程设计';
const BUILD=path.join(ROOT,'.pptx-build');
const FONT='Hiragino Sans GB';
const C={navy:'#15344B',teal:'#087F8C',blue:'#2769A8',ink:'#183448',muted:'#526879',light:'#EFF5F8',paper:'#FFFFFF',pale:'#DCECEF',white:'#FFFFFF',soft:'#B9D1DF'};
const P=Presentation.create({slideSize:{width:1280,height:720}});
P.theme.defaultFont=FONT;
P.theme.colorScheme={name:'蓝青规划方案',themeColors:{accent1:C.navy,accent2:C.teal,accent3:C.blue,accent4:'#80A9C5',accent5:'#A7C3CF',accent6:'#BECFD9',bg1:C.paper,bg2:C.light,tx1:C.ink,tx2:C.muted,dk1:'#102435',dk2:C.navy,lt1:C.white,lt2:C.light,hlink:C.blue,folHlink:C.teal}};
const source=`${ROOT}/开发计划/AI模拟面试与能力提升平台_开发方案.md`;
const sourcePpt='/Users/Admin/Library/Containers/com.tencent.xinWeChat/Data/Documents/xwechat_files/wxid_qbm26gpunjud22_5806/temp/drag/AI模拟面试与能力提升平台_课程设计答辩_优化版.pptx';
const texts=[];
function text(s,t,x,y,w,h,size=26,color=C.ink,bold=false,align='left'){
 const o=s.shapes.add({geometry:'textbox',name:t.replace(/\n/g,' ').slice(0,50),position:{left:x,top:y,width:w,height:h},fill:'none',line:{fill:'none',width:0}});
 o.text=t; o.text.style={typeface:FONT,fontSize:size,color,bold,alignment:align,verticalAlignment:'top',insets:0,autoFit:'none',wrap:'square'};
 return o;
}
function slide(title,{dark=false,notes='',refs='',foot=''}={}){
 const s=P.slides.add(); s.background.fill=dark?C.navy:C.paper;
 if(title)text(s,title,64,44,1152,66,44,dark?C.white:C.navy,true);
 const n=P.slides.items.length;
 text(s,String(n).padStart(2,'0'),1170,672,46,24,17,dark?C.soft:C.muted,false,'right');
 if(foot) text(s,foot,64,674,1080,24,16,dark?C.soft:C.muted);
 s.speakerNotes.text=`${notes}\n\n方案依据：${source}${refs?'，'+refs:''}`;
 texts.push({slide:n,title,notes}); return s;
}
function table(s,values,x,y,w,h,widths,size=23){
 const t=s.tables.add({rows:values.length,columns:values[0].length,left:x,top:y,width:w,height:h,columnWidths:widths,values});
 t.styleOptions={headerRow:true,bandedRows:false};
 t.borders.assign({style:'solid',fill:C.paper,width:0});
 for(let r=0;r<values.length;r++){
  t.rows[r].height=h/values.length;
  for(let c=0;c<values[0].length;c++){
   const cell=t.getCell(r,c);cell.fill=r===0?C.navy:(r%2===1?C.light:C.paper);
   cell.text.style={typeface:FONT,fontSize:r===0?size:size,color:r===0?C.white:C.ink,bold:r===0||c===0,insets:{left:14,right:14,top:10,bottom:10},verticalAlignment:'middle',autoFit:'none'};
  }
 }
 return t;
}
function item(s,n,title,body,x,y,w,{dark=false,size=26}={}){
 text(s,String(n).padStart(2,'0'),x,y,60,44,36,dark?C.soft:C.teal,true);
 text(s,title,x+76,y,w-76,42,29,dark?C.white:C.navy,true);
 text(s,body,x+76,y+50,w-76,86,size,dark?C.soft:C.muted);
}
// 01
{
 const s=slide('',{dark:true,refs:'§1–3',notes:'本次汇报介绍平台的规划方案。面向计算机相关专业学生，计划围绕岗位练习、反馈评估和能力提升建立完整业务流程。汇报重点为需求与范围、系统设计，以及开发和验收安排。'});
 text(s,'JavaEE 课程设计',76,68,900,42,24,C.soft);
 text(s,'AI 模拟面试\n与能力提升平台',76,181,1120,190,66,C.white,true);
 text(s,'规划方案汇报',80,411,1050,56,32,'#72D3D4',true);
 text(s,'李明泽　刘宏硕　林振荣',80,586,950,42,26,C.white);
 text(s,'需求分析　系统设计　实施计划',80,637,1000,30,19,C.soft);
}
// 02
{
 const s=slide('项目背景与建设目标',{refs:'§2',notes:'目标用户是计算机相关专业学生。方案从练习场景、反馈质量、岗位差异和个人经历四个方面分析需求。预期让一次练习产生可复盘的记录和可执行的下一步练习建议。本项目不提出就业率、提分幅度等未经验证的效果承诺。'});
 text(s,'面向计算机专业学生的日常求职训练',64,132,1140,44,29,C.teal,true);
 table(s,[['需求痛点','拟采用的设计'],['练习机会有限','按岗位发起面试，支持文字与语音输入'],['反馈缺少依据','结合评分理由、得分点和回答证据生成报告'],['通用题库缺少针对性','分别设计 Java 后端与 Web 前端能力模型'],['练习与个人经历脱节','引入简历分析、项目追问和技能对照']],64,204,1152,344,[330,822],25);
 text(s,'建设目标',64,584,164,40,27,C.navy,true);
 text(s,'让学生知道本次问题在哪里，以及下一次应练什么',248,584,952,60,29,C.teal,true);
}
//03
{
 const s=slide('角色与功能范围',{refs:'§2、§4、§6.1、§6.8',notes:'学生端计划覆盖注册登录、岗位选择、模拟面试、简历分析、报告、历史、成长和学习推荐。管理员端维护岗位、题库、知识库、评分权重、资源和用户。学生只访问本人的记录，管理员按角色授权管理公共数据。初期聚焦Java后端和Web前端两个岗位。简历支持文本型PDF、DOCX、MD和TXT。扫描件OCR、在线简历编辑和招聘投递不纳入课程设计范围。'});
 table(s,[['角色','主要用例','数据边界'],['学生','岗位选择、文字／语音面试\n简历分析、报告复盘、学习推荐','仅访问本人简历\n面试与成长记录'],['管理员','岗位与评分权重、题库、知识库\n学习资源、用户状态维护','管理公共业务数据\n按角色限制接口']],64,142,1152,268,[188,640,324],25);
 text(s,'初期支持',64,453,230,42,28,C.navy,true);
 text(s,'Java 后端开发工程师　　Web 前端工程师',316,453,900,42,28,C.teal,true);
 text(s,'范围边界',64,534,230,42,28,C.navy,true);
 text(s,'简历支持 PDF、DOCX、MD、TXT\n暂不纳入扫描件 OCR、在线简历编辑和招聘投递',316,531,900,90,25,C.muted);
}
//04
{
 const s=slide('核心业务流程',{refs:'§5、§6.5、§8、§13',dark:true,notes:'流程分成六个环节。学生先确定目标岗位，可选上传简历。系统根据岗位、难度和简历信息组卷，再开展多轮问答。结束后生成评分和证据报告，据此更新成长记录并给出学习建议。没有简历时仍可使用通用岗位面试。简历是个性化输入，不改变基本业务流程。'});
 item(s,1,'确定练习目标','选择岗位、难度、时长和输入方式',64,153,552,{dark:true});
 item(s,2,'准备面试输入','可选上传简历，分析技能与项目经历',674,153,542,{dark:true});
 item(s,3,'开展多轮面试','按题型组卷，围绕回答动态追问',64,316,552,{dark:true});
 item(s,4,'生成评估报告','汇总维度分、回答证据和改进建议',674,316,542,{dark:true});
 item(s,5,'安排下一次练习','按技能短板推荐题目和学习资源',64,479,552,{dark:true});
 item(s,6,'记录能力变化','保留历史面试，更新技能成长曲线',674,479,542,{dark:true});
}
//05
{
 const s=slide('技术选型与总体架构',{refs:'§3、§5',notes:'拟采用前后端分离的Spring Boot单体架构。浏览器端使用Vue 3、TypeScript和Element Plus，ECharts负责图表，语音录制和转写都在浏览器侧启动。Nginx负责静态资源和接口转发。后端采用Java 17、Spring MVC、Spring Security和MyBatis-Plus。表现层处理请求和校验，业务层编排面试、报告和AI调用，数据访问层负责持久化。MySQL保存业务数据，Redis用于登录状态、会话缓存和限流。AI通过独立Provider接口接入，以便替换模型和离线运行。版本拟按开发方案统一管理。'});
 table(s,[['层次','拟选技术','主要职责'],['浏览器端','Vue 3 + TypeScript + Element Plus\nPinia、ECharts、浏览器语音 API','学生端／管理端\n交互、状态和图表'],['接入层','Nginx + REST + WebSocket','静态页面、接口转发\n实时消息与连接管理'],['业务层','Java 17 + Spring Boot 3.3.x\nSpring MVC、Security、MyBatis-Plus','认证授权、业务编排\n事务控制与异步任务'],['数据与 AI','MySQL 8.0 + Redis 7\nOpenAI 兼容接口 + Mock Provider','业务持久化、缓存限流\n模型生成与离线兜底']],64,143,1152,412,[172,588,392],23);
 text(s,'分层约束',64,589,164,40,27,C.navy,true);
 text(s,'Controller 接收请求，Service 处理业务，Mapper 访问数据',250,588,966,64,26,C.teal,true);
}
//06
{
 const s=slide('数据库与接口设计',{refs:'§9、§10',notes:'数据模型规划12张业务表。账户与配置包括sys_user、user_ai_config。岗位与内容包括position、question、knowledge_chunk、learning_resource。面试评估包括interview_session、interview_message、evaluation_report、ability_record。简历包括resume和resume_analysis。用户可拥有多个会话和简历，会话包含多条消息并关联报告。报告和能力更新以来源会话保证幂等，逐题证据以快照保存。接口规划51个REST：认证用户5、岗位3、面试10、成长3、管理18、简历8、AI配置4，另设1个WebSocket端点。设计将统一响应、错误码和归属校验。'});
 text(s,'12 张业务表',64,138,640,50,35,C.teal,true);
 table(s,[['数据域','核心实体'],['账户与配置','用户、用户 AI 服务配置'],['岗位与内容','岗位、题目、知识片段、学习资源'],['面试与评估','会话、消息、报告、能力记录'],['简历与分析','简历、简历分析结果']],64,214,720,340,[190,530],23);
 text(s,'51',857,139,232,90,66,C.navy,true);
 text(s,'REST 接口',862,234,330,40,27,C.navy,true);
 text(s,'认证 5　岗位 3　面试 10\n成长 3　管理 18\n简历 8　AI 配置 4',858,300,358,129,24,C.muted);
 text(s,'1 个 WebSocket 端点',857,470,358,48,27,C.teal,true);
 text(s,'推送问题、进度与报告通知',857,525,358,66,23,C.muted);
 text(s,'关系主线：用户拥有会话，会话关联消息、报告和能力记录；简历可选关联会话',64,594,1130,60,24,C.ink);
}
//07
{
 const s=slide('多轮面试与动态追问',{refs:'§6.3、§6.5、§10.6、§13.1',notes:'计划每场选取5至8道主问题，题型目标比例为技术50%、项目20%、场景20%、行为10%。主问题在开始时锁定，后续难度调整主要作用于追问。会话从CREATED进入RUNNING，再在WAITING_USER与PROCESSING_AI间交替，最终进入FINISHED，也可能因中止或超时进入ABORTED和TIMEOUT。回答先持久化，再异步调用AI。WebSocket通知和REST对账配合恢复连接。每道主问题最多追问3次。连续两轮低分时降低追问难度，高分时增加深度，不在回答期间重新改变主问题组卷。'});
 text(s,'每场 5–8 道主问题，每道主问题最多追问 3 次',64,134,1152,43,29,C.teal,true);
 table(s,[['回答情况','拟采用的追问策略'],['缺少知识点／表述模糊','补问缺失内容，要求举例或解释原因'],['出现技术错误','围绕边界条件、原因和后果继续确认'],['回答完整／连续高分','增加追问深度，结合项目或替代方案'],['连续低分／达到追问上限','降低追问难度，或进入下一道主问题']],64,205,1152,335,[360,792],25);
 text(s,'会话控制',64,582,174,40,27,C.navy,true);
 text(s,'创建、运行、等待回答、AI 处理与终态均由后端控制\n回答异步受理，采用 WebSocket 通知与 REST 对账恢复页面',252,577,964,78,24,C.muted);
}
//08
{
 const s=slide('AI 调用与轻量 RAG 设计',{refs:'§6.4、§6.6、§14',notes:'轻量RAG采用MySQL全文检索与岗位、技能标签过滤，召回3至5条知识片段作为模型上下文。输入包括题干、参考答案、评分要点、学生回答以及可选简历摘要。AiProvider封装问题生成、答案评估、报告生成、简历分析与题干改写。计划使用OpenAI兼容Chat API，默认可配置Qwen-Plus，同时提供Mock规则与模板。用户可以配置自己的端点、密钥和模型，未配置时使用平台默认。规则引擎控制状态、轮次和上限，模型输出接受结构化JSON解析与约束校验。模型失败先容错解析和重试，再使用Mock，以保证演示路径可用。全文检索不是向量检索，规模定位于课程设计。'});
 item(s,1,'提取检索线索','从题目、回答和岗位能力模型提取关键词与技能标签',64,148,648,{size:24});
 item(s,2,'检索岗位知识','MySQL FULLTEXT 配合标签过滤\n召回 3–5 条相关知识片段',64,304,648,{size:24});
 item(s,3,'组装提示词并校验输出','结合参考答案与可选简历摘要，要求结构化 JSON',64,460,648,{size:24});
 text(s,'AiProvider 统一封装',792,153,424,48,30,C.navy,true);
 text(s,'平台默认模型\n用户自配端点与模型\nMock 规则与模板',792,229,424,140,27,C.muted);
 text(s,'调用失败处理',792,431,424,45,29,C.teal,true);
 text(s,'解析容错、重试与降级\n业务规则控制轮次和状态\n避免依赖模型决定流程边界',792,499,424,130,25,C.muted);
}
//09
{
 const s=slide('多维评分与成长推荐',{refs:'§7、§8',notes:'图中展示默认总分构成：内容50%、表达30%、应变10%、岗位匹配10%，是设计权重而非测试成绩。内容分进一步由技术正确性30%、知识深度25%、逻辑严谨性20%、项目证据15%、岗位匹配10%组成。表达分由清晰度30%、流畅度20%、语速与停顿20%、自信度15%、沟通完整性15%构成。岗位可配置权重。报告展示文字5维、语音6维，维度包括技术正确性、知识深度、逻辑严谨性、岗位匹配、沟通表达以及语音表现。文字面试不以0补缺失语音维度。报告应包含逐题证据、亮点、不足和具体建议，证据快照保存后读取不再调AI。成长更新采用旧掌握度乘0.7加本次得分乘0.3，首次直接取本次分，并按来源会话保证只更新一次。推荐优先级等于100减掌握度，再乘岗位技能权重。'});
 text(s,'默认总分构成',64,137,552,45,29,C.navy,true);
 const ch=s.charts.add('doughnut',{position:{left:64,top:201,width:520,height:330},categories:['内容','表达','应变','岗位匹配'],series:[{name:'默认评分权重',values:[.5,.3,.1,.1],valuesFormatCode:'0%',points:[{idx:0,fill:C.navy},{idx:1,fill:C.teal},{idx:2,fill:'#3F6F8F'},{idx:3,fill:'#557E8E'}]}],hasLegend:true,legend:{position:'bottom',textStyle:{fontSize:22,fill:C.ink}},doughnutOptions:{holeSize:60,firstSliceAngle:270},dataLabels:{showPercent:true,showValue:false,position:'bestFit',textStyle:{fontSize:24,bold:true,fill:C.white}},chartFill:'none',chartLine:{fill:'none',width:0},plotAreaFill:'none'});
 applyPresentationChartFont(ch,{fontFamily:FONT});
 text(s,'文字报告 5 维　语音报告 6 维',64,565,576,48,25,C.teal,true);
 text(s,'技术正确性、知识深度、逻辑、岗位匹配、沟通\n语音模式增加语音表现，逐题附证据与理由',64,608,576,58,20,C.muted);
 text(s,'成长记录',682,144,534,43,30,C.navy,true);
 text(s,'新掌握度 = 旧值 × 0.7\n　　　　　 + 本次得分 × 0.3',682,221,534,104,30,C.teal,true);
 text(s,'首次评估取本次得分，同场面试只计入一次',682,347,534,70,24,C.muted);
 text(s,'推荐优先级',682,442,534,43,30,C.navy,true);
 text(s,'(100 − 当前掌握度)\n× 岗位技能权重',682,508,534,90,30,C.teal,true);
 text(s,'优先推荐短板技能对应的资料、题目和练习',682,619,534,38,20,C.muted);
}
//10
{
 const s=slide('简历分析与个性化面试',{refs:'§6.5、§6.8、§13.3–13.4',notes:'拟支持文本型PDF、DOCX、MD、TXT，使用PDFBox、POI或文本读取完成抽取。送入模型前对手机号、邮箱和身份证等指定字段脱敏。简历分析的六维及默认权重为基础信息10%、教育背景10%、技能匹配25%、项目经历25%、实践经历10%、表达规范20%。建议数量为3至8条，并附原文证据，按维度分数重算HIGH、MEDIUM和LOW等级。高风险为维度分低于40，中风险为40至69，低风险为70以上且满足优势条件。选择已分析简历后，先预览命中岗位技能和缺口，再在原题型比例和难度带内提高简历相关题优先级。题干改写绑定项目语境但保留questionId、原题参考答案和评分要点；改写失败整场回退原题。追问结合项目经历，报告对照自述与实测。用户不传简历参数时仍使用普通面试流程。'});
 text(s,'简历分析',64,138,550,45,31,C.navy,true);
 table(s,[['评分维度','默认权重'],['基础信息／教育背景','10% / 10%'],['技能匹配／项目经历','25% / 25%'],['实践经历／表达规范','10% / 20%']],64,211,550,268,[386,164],23);
 text(s,'文本抽取与敏感字段脱敏\n输出 3–8 条建议，附原文证据\n按高、中、低风险分级呈现',64,522,552,124,25,C.muted);
 text(s,'个性化面试',676,138,540,45,31,C.navy,true);
 const rows=[['面试前','预览简历技能与岗位要求的匹配情况'],['组卷时','优先选择与简历技能、项目相关的题'],['面试中','改写题干并围绕项目经历深挖'],['报告中','对照简历自述与相关问题的回答表现']];
 rows.forEach((r,i)=>{text(s,r[0],676,216+i*93,118,36,25,C.teal,true);text(s,r[1],813,214+i*93,403,67,25,C.ink);});
 text(s,'设计约束：保留原题 ID、考查点与评分基准',676,613,540,42,23,C.teal,true);
}
//11
{
 const s=slide('页面规划与语音交互',{refs:'§6.7、§11',notes:'学生端规划登录、岗位、面试设置、面试房间、报告、历史、成长、推荐、简历列表和详情、个人中心与AI配置。管理端规划看板、岗位、题库、知识库、资源和用户维护。面试房间重点展示问题、回答输入、计时、轮次与追问次数。语音模式由浏览器MediaRecorder采集录音，Chrome Web Speech API转写，用户可检查文本后提交音频和转写。语音分析仅用时长、字数、估算语速、停顿等可解释信号，不做复杂情绪识别。转写依赖浏览器和服务可用性，应提供手工转写或文字方式。'});
 table(s,[['页面区域','拟展示内容'],['练习入口','岗位要求、面试参数、可选简历与重点考查技能'],['面试房间','当前问题、文字／语音输入、倒计时、轮次与追问数'],['复盘与成长','总分、能力雷达、逐题证据、历史记录与学习建议'],['管理与配置','岗位题库维护、评分权重、知识资源、个人 AI 配置']],64,143,1152,323,[238,914],24);
 text(s,'语音流程',64,512,185,43,28,C.navy,true);
 text(s,'浏览器录音　语音转写　文本校对　音频与文字提交',268,512,948,45,27,C.teal,true);
 text(s,'评价使用回答时长、字数、语速和停顿等信号\n识别不可用时提供手工转写或文字输入',268,578,948,70,24,C.muted);
}
//12
{
 const s=slide('安全、降级与部署方案',{refs:'§14、§15、§18',notes:'安全设计覆盖身份认证、角色授权与数据归属。密码使用BCrypt，JWT注销信息放入Redis黑名单。简历在送模型前遮蔽指定敏感字段，但不声称完全匿名化。上传文件需校验扩展名和魔数，UUID命名并检查路径，文件保存在受保护目录。用户AI密钥采用AES-256-GCM密文存储，接口只返回掩码，日志避免记录密钥和Token。模型超时或结构错误经过解析容错和一次重试后降级Mock，会话连续失败可锁定Mock。WS断连后退避重连和REST轮询对账，报告失败允许幂等重试。部署采用Docker Compose管理nginx、frontend构建初始化容器、backend、mysql和redis五个服务。持久化数据库与上传目录。离线演示以Mock文字链路为基础，浏览器语音转写可能依赖外部网络。'});
 table(s,[['设计重点','拟采用的措施'],['认证与数据隔离','BCrypt + JWT + 角色权限，所有个人资源校验归属'],['简历与密钥安全','敏感字段脱敏、文件白名单与魔数校验、密钥加密存储'],['模型与网络异常','解析容错、重试与 Mock 降级，断线重连与 REST 对账'],['数据一致性','回答先保存，报告可重试，能力更新按来源会话去重']],64,145,1152,326,[264,888],24);
 text(s,'Docker Compose 部署',64,518,520,45,30,C.navy,true);
 text(s,'Nginx　前端构建容器　后端　MySQL　Redis',64,579,1152,44,27,C.teal,true);
 text(s,'数据库与上传目录持久化；离线演示优先使用 Mock 文字面试',64,634,1130,32,20,C.muted);
}
//13
{
 const s=slide('测试计划与验收目标',{refs:'§16、§20',notes:'本页所有数字均为计划中的目标，不是实测结果。单元测试覆盖评分、组卷、状态机、脱敏、配额和推荐规则。集成测试覆盖鉴权、资源归属、会话与报告事务以及简历链路。端到端测试覆盖学生和管理员主要路径，另安排浏览器真实麦克风和模型服务验证。AI质量测试拟对每岗位准备20条人工标注问答，好中差三档，目标至少80%的样本与人工基准评分差不超过15分。后端行覆盖率门禁至少60%；前端核心目录行覆盖至少70%、分支覆盖至少60%。验收包括双岗位、每岗至少20题、4类题型、文字语音、动态追问、证据报告、历史成长推荐，以及Compose启动与Mock离线运行。简历增加格式、脱敏、评分建议和个性化题干基准检查。'});
 table(s,[['验收方向','计划检查项与目标'],['业务流程','2 个岗位，每岗至少 20 题、覆盖 4 类题型\n贯通文字／语音面试、报告、历史、成长与推荐'],['AI 与评分','每岗准备 20 条人工标注问答\n至少 80% 样本与人工基准分差不超过 15 分'],['简历与个性化','验证 4 种格式、脱敏、六维评分与证据建议\n校验个性化改写保留原题评分基准'],['工程质量','后端行覆盖率目标 ≥60%，前端行 ≥70%／分支 ≥60%\n检查权限隔离、异常恢复、Compose 启动和离线链路']],64,149,1152,422,[228,924],23);
 text(s,'测试层次：单元测试、接口集成测试、端到端测试与 AI 质量抽测',64,612,1152,45,26,C.teal,true);
}
//14
{
 const s=slide('项目分工与六周开发计划',{refs:'§17',notes:`人员分工依据原PPT第11页，仅表示方案阶段职责：李明泽负责总体方案、需求整理和数据库设计；刘宏硕负责面试流程、AI追问与评分规则；林振荣负责页面原型、语音方案和测试计划。实施计划先按六周完成基础工程、文字面试、报告、语音知识库、推荐管理和测试部署。前端页面随业务链路并行设计与联调。简历分析、个性化面试和用户AI配置作为主流程稳定后的增量阶段，具体排期根据基线开发和测试情况调整。六周为基线功能的规划周期，增量功能另行细化排期。\n分工来源：${sourcePpt}，第11页。`});
 table(s,[['成员','方案阶段职责'],['李明泽','总体方案、需求整理、数据库设计'],['刘宏硕','面试流程、AI 追问与评分规则设计'],['林振荣','页面原型、语音输入方案、测试计划']],64,138,1152,224,[228,924],24);
 const week=[['W1','基础工程\n认证、岗位与题库'],['W2','文字面试\n状态机与动态追问'],['W3','报告历史\n评分与证据记录'],['W4','语音知识库\n转写与轻量 RAG'],['W5','提升管理\n推荐与后台维护'],['W6','测试部署\n验收与演示准备']];
 table(s,[week.map(r=>r[0]),week.map(r=>r[1])],64,407,1152,151,[192,192,192,192,192,192],21);
 text(s,'增量规划',64,597,174,40,27,C.navy,true);
 text(s,'主流程稳定后安排简历分析、个性化面试和用户 AI 配置',252,594,964,68,25,C.teal,true);
}
//15
{
 const s=slide('预期效果与后续扩展',{dark:true,refs:'§2、§3.5、§20',notes:'结束汇报时回到方案目标。预期为学生提供可重复的分岗位面试训练，利用评分证据帮助复盘，并通过学习推荐和成长记录安排后续练习。从课程设计角度体现JavaEE分层、权限、数据库、事务、实时通信与AI接口集成。后续扩展可考虑更多岗位、知识检索优化和更细致的评分校准。扩展以核心流程的可用性与验收为前提。'});
 item(s,1,'预期学习价值','分岗位开展练习，用回答证据解释评分，按短板安排下一步训练',64,160,1152,{dark:true,size:28});
 item(s,2,'课程设计重点','体现后端分层、权限控制、数据建模、实时通信与 AI 服务集成',64,330,1152,{dark:true,size:28});
 item(s,3,'后续扩展方向','增加岗位与题库，优化知识检索，持续校准评分与推荐规则',64,500,1152,{dark:true,size:28});
}
await fs.mkdir(path.join(BUILD,'renders'),{recursive:true});
await (await PresentationFile.exportPptx(P)).save(path.join(BUILD,'candidate.pptx'));
await fs.writeFile(path.join(BUILD,'content.json'),JSON.stringify(texts,null,2));
for(let i=0;i<P.slides.items.length;i++){
 const s=P.slides.items[i];
 await fs.writeFile(path.join(BUILD,'renders',`slide-${String(i+1).padStart(2,'0')}.png`),new Uint8Array(await (await P.export({slide:s,format:'png',scale:1})).arrayBuffer()));
 const layout=await s.export({format:'layout'});await fs.writeFile(path.join(BUILD,'renders',`slide-${String(i+1).padStart(2,'0')}.json`),await layout.text());
}
console.log('Created',P.slides.items.length,'slides');
