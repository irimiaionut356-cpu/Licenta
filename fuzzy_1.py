def levenshtein_dis(s1,s2):
    m,n=len(s1),len(s2)
    dp=[[0]*(n+1) for _ in range(m+1)]

    for i in range(m+1):
        dp[i][0]=i
    for j in range(n+1):
        dp[0][j]=j
    for i in range (1,m+1):
        for j in range (1,n+1):
            cost=0 if s1[i-1].lower()==s2[j-1].lower() else 1
            dp[i][j]=min(
                dp[i-1][j]+1,
                dp[i][j-1]+1,
                dp[i-1][j-1]+cost
            )
    return dp[m][n]
def name_sim(s1,s2):
    dist=levenshtein_dis(s1,s2)
    max_len=max(len(s1),len(s2))
    if max_len==0:
        return 1.0
    return 1-dist/max_len
def get_matches(scanned_name,all_prod,top_n=3):
    scores=[]
    for prod in all_prod:
        score=name_sim(scanned_name,prod['name'])
        scores.append((prod,score))
    scores.sort(key=lambda x: x[1],reverse=True)
    return scores[:top_n]