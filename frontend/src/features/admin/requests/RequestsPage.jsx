import {useState} from "react";
import {useLoaderData,useRevalidator,useSearchParams} from "react-router-dom";
import {Record} from "../components/Record";
import {SearchBox} from "../components/SearchBox";
import {formatDate} from "../../../utils/formatDate";
import {requestStatuses} from "./history";
export {loadHistory} from "./history";
export function RequestsPage(){
 const {status,rows}=useLoaderData();
 const [,setParams]=useSearchParams();
 const {state,revalidate}=useRevalidator();
 const [query,setQuery]=useState("");
 const visible=rows?.filter(r=>[r.name,r.studentNo,r.itemTitle,r.phone].some(v=>String(v??"").includes(query.trim())));
 return <>
 <label>신청 상태<select value={status} onChange={e=>setParams({status:e.target.value})}>{Object.entries(requestStatuses).map(([key,label])=><option key={key} value={key}>{label}</option>)}</select></label>
 <SearchBox query={query} setQuery={setQuery}/>
 {!rows && <section><p role="alert">지난 신청을 조회할 수 없어요.</p><button disabled={state==="loading"} onClick={()=>revalidate()}>다시 조회</button></section>}
 {rows && !visible.length && <p>{query.trim()?"검색 결과가 없어요.":status==="PENDING"?"대기 중인 신청이 없어요.":"지난 신청이 없어요."}</p>}
 {visible?.map(r=><Record key={r.id} title={r.itemTitle+" · "+r.name} info={[r.studentNo,r.faculty,r.department,r.phone,formatDate(r.createdAt)].filter(Boolean).join(" · ")}>
 {r.cancelReason && <p>취소 사유 · {r.cancelReason}</p>}
 </Record>)}
 </>;
}
