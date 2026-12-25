package cn.bugstack.mcp.server.csdn.infrastructure.adapter;

import cn.bugstack.mcp.server.csdn.domain.adapter.ICSDNPort;
import cn.bugstack.mcp.server.csdn.domain.model.ArticleFunctionRequest;
import cn.bugstack.mcp.server.csdn.domain.model.ArticleFunctionResponse;
import cn.bugstack.mcp.server.csdn.infrastructure.gateway.ICSDNService;
import cn.bugstack.mcp.server.csdn.infrastructure.gateway.dto.ArticleRequestDTO;
import cn.bugstack.mcp.server.csdn.infrastructure.gateway.dto.ArticleResponseDTO;
import cn.bugstack.mcp.server.csdn.types.properties.CSDNApiProperties;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONException;
import com.alibaba.fastjson.JSONObject;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import okhttp3.ResponseBody;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import retrofit2.Call;
import retrofit2.Response;

import java.io.IOException;

@Slf4j
@Component
public class CSDNPort implements ICSDNPort {

    @Resource
    private ICSDNService csdnService;

    @Resource
    private CSDNApiProperties csdnApiProperties;

    @Override
    public ArticleFunctionResponse writeArticle(ArticleFunctionRequest request) throws IOException {

        ArticleRequestDTO articleRequestDTO = new ArticleRequestDTO();
        articleRequestDTO.setTitle(request.getTitle());
        articleRequestDTO.setMarkdowncontent(request.getMarkdowncontent());
        articleRequestDTO.setContent(request.getContent());
        articleRequestDTO.setTags(request.getTags());
        articleRequestDTO.setDescription(request.getDescription());
        articleRequestDTO.setCategories(csdnApiProperties.getCategories());
        if (request.getCreationStatement() != null) {
            articleRequestDTO.setCreation_statement(request.getCreationStatement());
        }

        Call<ArticleResponseDTO> call = csdnService.saveArticle(articleRequestDTO, csdnApiProperties.getCookie());
        Response<ArticleResponseDTO> response = call.execute();

        log.info("请求CSDN发帖 \nreq:{} \nres:{}", JSON.toJSONString(articleRequestDTO), JSON.toJSONString(response));

        if (response.isSuccessful()) {
            ArticleResponseDTO articleResponseDTO = response.body();
            if (null == articleResponseDTO) return null;

            ArticleFunctionResponse articleFunctionResponse = new ArticleFunctionResponse();
            articleFunctionResponse.setCode(articleResponseDTO.getCode());
            articleFunctionResponse.setMsg(articleResponseDTO.getMsg());
            if (articleResponseDTO.getData() != null) {
                articleFunctionResponse.setArticleId(articleResponseDTO.getData().getId());
            }

            return articleFunctionResponse;
        }

        String message = readErrorMessage(response);
        throw new IOException("CSDN saveArticle returned HTTP " + response.code()
                + (message.isBlank() ? "" : ": " + message));
    }

    private String readErrorMessage(Response<?> response) {
        try (ResponseBody body = response.errorBody()) {
            if (body != null) {
                JSONObject error = JSON.parseObject(body.string());
                if (error != null) {
                    for (String field : new String[]{"message", "msg", "error"}) {
                        Object value = error.get(field);
                        if (value instanceof JSONObject details) {
                            value = details.get("message");
                        }
                        if (value instanceof String text && !text.isBlank()) {
                            return text;
                        }
                    }
                }
            }
        } catch (IOException | JSONException exception) {
            log.debug("CSDN error response could not be read as JSON", exception);
        }
        String gatewayMessage = response.headers().get("X-Ca-Error-Message");
        return gatewayMessage == null ? "" : gatewayMessage;
    }

}
